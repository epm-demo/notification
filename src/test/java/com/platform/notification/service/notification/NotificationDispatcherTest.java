package com.platform.notification.service.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.platform.notification.domain.recipient.Channel;
import com.platform.notification.domain.recipient.Recipient;
import com.platform.notification.domain.recipient.RecipientRepository;
import com.platform.notification.service.channel.ChannelRegistry;
import com.platform.notification.service.channel.NotificationChannel;
import com.platform.notification.support.NotificationFixtures;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class NotificationDispatcherTest {

    private static final UUID CLIENT_ID = UUID.randomUUID();
    private static final String ADDRESS = "jane.doe@example.com";
    private static final Recipient RECIPIENT = new Recipient(CLIENT_ID, Channel.EMAIL, ADDRESS, "Acme");

    private final NotificationTexts texts = NotificationFixtures.englishTexts();
    private final Notification notification = spy(new OrderRejectedNotification(CLIENT_ID, "SF-1", "Out of season"));

    @Mock
    private RecipientRepository recipientRepository;

    @Mock
    private NotificationChannel emailChannel;

    private NotificationDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        when(emailChannel.channel()).thenReturn(Channel.EMAIL);
        var properties = NotificationFixtures.everyKindRoutedTo(List.of(Channel.EMAIL));
        var registry = new ChannelRegistry(List.of(emailChannel), properties);
        dispatcher = new NotificationDispatcher(properties, recipientRepository, registry, texts);
    }

    @Test
    void dispatch_shouldSendThroughEveryRoutedChannel_whenRecipientsExist() {
        when(recipientRepository.find(CLIENT_ID, Channel.EMAIL)).thenReturn(Optional.of(RECIPIENT));

        dispatcher.dispatch(notification);

        var order = inOrder(recipientRepository, notification, emailChannel);
        order.verify(recipientRepository).find(CLIENT_ID, Channel.EMAIL);
        order.verify(notification).compose(texts);
        order.verify(emailChannel).send(RECIPIENT, expectedMessage());
        verifyNoMoreInteractions(recipientRepository);
    }

    @Test
    void dispatch_shouldThrowRecipientNotFound_whenRecipientMissing() {
        when(recipientRepository.find(CLIENT_ID, Channel.EMAIL)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> dispatcher.dispatch(notification))
                .isInstanceOfSatisfying(RecipientNotFoundException.class, failure -> {
                    assertThat(failure.clientId()).isEqualTo(CLIENT_ID);
                    assertThat(failure.channel()).isEqualTo(Channel.EMAIL);
                });
    }

    @Test
    void dispatch_shouldSendNothing_whenAnyRecipientMissing() {
        when(recipientRepository.find(CLIENT_ID, Channel.EMAIL)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> dispatcher.dispatch(notification)).isInstanceOf(RecipientNotFoundException.class);

        verify(notification, never()).compose(any());
        verify(emailChannel, never()).send(any(), any());
    }

    @Test
    void dispatch_shouldPropagateFailure_whenChannelFails() {
        when(recipientRepository.find(CLIENT_ID, Channel.EMAIL)).thenReturn(Optional.of(RECIPIENT));
        var failure = new IllegalStateException("channel unavailable");
        doThrow(failure).when(emailChannel).send(any(), any());

        assertThatThrownBy(() -> dispatcher.dispatch(notification)).isSameAs(failure);
    }

    @Test
    void dispatch_shouldLogSentWithoutAddress_whenSent(CapturedOutput output) {
        when(recipientRepository.find(CLIENT_ID, Channel.EMAIL)).thenReturn(Optional.of(RECIPIENT));

        dispatcher.dispatch(notification);

        assertThat(output.getAll())
                .contains("NOTIFICATION_SENT")
                .contains(CLIENT_ID.toString())
                .doesNotContain(ADDRESS);
    }

    @Test
    void dispatchIfRecipientsKnown_shouldSendAndReturnTrue_whenRecipientsExist() {
        when(recipientRepository.find(CLIENT_ID, Channel.EMAIL)).thenReturn(Optional.of(RECIPIENT));

        var dispatched = dispatcher.dispatchIfRecipientsKnown(notification);

        assertThat(dispatched).isTrue();
        verify(emailChannel).send(RECIPIENT, expectedMessage());
    }

    @Test
    void dispatchIfRecipientsKnown_shouldSendNothingAndReturnFalse_whenRecipientMissing() {
        when(recipientRepository.find(CLIENT_ID, Channel.EMAIL)).thenReturn(Optional.empty());

        var dispatched = dispatcher.dispatchIfRecipientsKnown(notification);

        assertThat(dispatched).isFalse();
        verify(emailChannel, never()).send(any(), any());
    }

    @Test
    void dispatchIfRecipientsKnown_shouldPropagateFailure_whenChannelFails() {
        when(recipientRepository.find(CLIENT_ID, Channel.EMAIL)).thenReturn(Optional.of(RECIPIENT));
        var failure = new IllegalStateException("channel unavailable");
        doThrow(failure).when(emailChannel).send(any(), any());

        assertThatThrownBy(() -> dispatcher.dispatchIfRecipientsKnown(notification)).isSameAs(failure);
    }

    private NotificationMessage expectedMessage() {
        return new OrderRejectedNotification(CLIENT_ID, "SF-1", "Out of season").compose(texts);
    }
}
