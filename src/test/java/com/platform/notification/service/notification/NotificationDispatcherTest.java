package com.platform.notification.service.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.recipient.Recipient;
import com.platform.notification.repositories.RecipientRepository;
import com.platform.notification.service.channel.ChannelRegistry;
import com.platform.notification.service.channel.NotificationChannel;
import com.platform.notification.service.exceptions.RecipientNotFoundException;
import com.platform.notification.support.NotificationFixtures;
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
    private ChannelRegistry channelRegistry;

    @Mock
    private NotificationChannel emailChannel;

    private NotificationDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        dispatcher = new NotificationDispatcher(recipientRepository, channelRegistry, texts);
    }

    @Test
    void dispatch_shouldSendThroughRecipientChannel_whenRecipientExists() {
        givenRecipientKnown();

        dispatcher.dispatch(notification);

        var order = inOrder(recipientRepository, notification, channelRegistry, emailChannel);
        order.verify(recipientRepository).findByClientId(CLIENT_ID);
        order.verify(notification).compose(texts);
        order.verify(channelRegistry).channelFor(Channel.EMAIL);
        order.verify(emailChannel).send(RECIPIENT, expectedMessage());
    }

    @Test
    void dispatch_shouldThrowRecipientNotFoundWithClientId_whenClientIsUnknown() {
        givenRecipientUnknown();

        assertThatThrownBy(() -> dispatcher.dispatch(notification))
                .isInstanceOfSatisfying(RecipientNotFoundException.class,
                        failure -> assertThat(failure.clientId()).isEqualTo(CLIENT_ID))
                .hasMessageContaining(CLIENT_ID.toString());
    }

    @Test
    void dispatch_shouldSendNothing_whenRecipientMissing() {
        givenRecipientUnknown();

        assertThatThrownBy(() -> dispatcher.dispatch(notification)).isInstanceOf(RecipientNotFoundException.class);

        verify(notification, never()).compose(any());
        verifyNoInteractions(channelRegistry, emailChannel);
    }

    @Test
    void dispatch_shouldPropagateFailure_whenChannelFails() {
        givenRecipientKnown();
        var failure = new IllegalStateException("channel unavailable");
        doThrow(failure).when(emailChannel).send(any(), any());

        assertThatThrownBy(() -> dispatcher.dispatch(notification)).isSameAs(failure);
    }

    @Test
    void dispatch_shouldLogSentWithoutAddress_whenSent(CapturedOutput output) {
        givenRecipientKnown();

        dispatcher.dispatch(notification);

        assertThat(output.getAll())
                .contains("NOTIFICATION_SENT")
                .contains(CLIENT_ID.toString())
                .doesNotContain(ADDRESS);
    }

    @Test
    void dispatchIfRecipientKnown_shouldSendAndReturnTrue_whenRecipientExists() {
        givenRecipientKnown();

        var dispatched = dispatcher.dispatchIfRecipientKnown(notification);

        assertThat(dispatched).isTrue();
        verify(emailChannel).send(RECIPIENT, expectedMessage());
    }

    @Test
    void dispatchIfRecipientKnown_shouldSendNothingAndReturnFalse_whenRecipientMissing() {
        givenRecipientUnknown();

        var dispatched = dispatcher.dispatchIfRecipientKnown(notification);

        assertThat(dispatched).isFalse();
        verifyNoInteractions(channelRegistry, emailChannel);
    }

    @Test
    void dispatchIfRecipientKnown_shouldPropagateFailure_whenChannelFails() {
        givenRecipientKnown();
        var failure = new IllegalStateException("channel unavailable");
        doThrow(failure).when(emailChannel).send(any(), any());

        assertThatThrownBy(() -> dispatcher.dispatchIfRecipientKnown(notification)).isSameAs(failure);
    }

    private void givenRecipientKnown() {
        when(recipientRepository.findByClientId(CLIENT_ID)).thenReturn(Optional.of(RECIPIENT));
        when(channelRegistry.channelFor(Channel.EMAIL)).thenReturn(emailChannel);
    }

    private void givenRecipientUnknown() {
        when(recipientRepository.findByClientId(CLIENT_ID)).thenReturn(Optional.empty());
    }

    private NotificationMessage expectedMessage() {
        return new OrderRejectedNotification(CLIENT_ID, "SF-1", "Out of season").compose(texts);
    }
}
