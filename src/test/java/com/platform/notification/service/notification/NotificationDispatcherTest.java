package com.platform.notification.service.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.recipient.EmailContact;
import com.platform.notification.entities.recipient.NotificationPreferences;
import com.platform.notification.entities.recipient.Recipient;
import com.platform.notification.entities.recipient.TelegramContact;
import com.platform.notification.entities.telegram.LinkStatus;
import com.platform.notification.repositories.InboxRepository;
import com.platform.notification.repositories.RecipientRepository;
import com.platform.notification.service.channel.ChannelRegistry;
import com.platform.notification.service.channel.NotificationChannel;
import com.platform.notification.service.exceptions.MissingContactException;
import com.platform.notification.service.exceptions.RecipientNotFoundException;
import com.platform.notification.service.payload.EventReference;
import com.platform.notification.support.NotificationFixtures;
import java.time.Instant;
import java.util.Map;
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

    private static final UUID CLIENT_ID = UUID.fromString("5d2b7e64-0c1f-4a8e-b3f9-7a6c2e9d1b40");
    private static final String ADDRESS = "jane.doe@example.com";
    private static final EmailContact EMAIL = new EmailContact(ADDRESS);
    private static final TelegramContact TELEGRAM = new TelegramContact(555, "Jane", LinkStatus.LINKED, Instant.EPOCH);
    private static final TelegramContact BLOCKED_TELEGRAM = new TelegramContact(555, "Jane", LinkStatus.BLOCKED,
            Instant.EPOCH);
    private static final NotificationPreferences TELEGRAM_FOR_REJECTED = new NotificationPreferences(
            Map.of(NotificationKind.ORDER_REJECTED, Channel.TELEGRAM));
    private static final Recipient RECIPIENT = new Recipient(CLIENT_ID, "Acme", Map.of(Channel.EMAIL, EMAIL),
            NotificationPreferences.none());
    private static final UUID EVENT_ID = UUID.fromString("8c4e2a1f-6b3d-4f5e-9a7c-1d2e3f4a5b6c");
    private static final EventReference EVENT = new EventReference(EVENT_ID, "OrderRejected");

    private final NotificationTexts texts = NotificationFixtures.englishTexts();
    private final Notification notification = new OrderRejectedNotification(CLIENT_ID, "SF-1", "Out of season");

    @Mock
    private RecipientRepository recipientRepository;

    @Mock
    private InboxRepository inboxRepository;

    @Mock
    private ChannelRegistry channelRegistry;

    @Mock
    private NotificationChannel emailChannel;

    @Mock
    private NotificationChannel telegramChannel;

    private NotificationDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        dispatcher = new NotificationDispatcher(recipientRepository, inboxRepository, channelRegistry, texts);
        lenient().when(inboxRepository.recordIfAbsent(any(), any())).thenReturn(true);
    }

    @Test
    void dispatch_shouldSendThroughPreferredChannelOnly_whenKindPrefersTelegram() {
        givenRecipient(new Recipient(CLIENT_ID, "Acme", Map.of(Channel.EMAIL, EMAIL, Channel.TELEGRAM, TELEGRAM),
                TELEGRAM_FOR_REJECTED));
        when(channelRegistry.channelFor(Channel.TELEGRAM)).thenReturn(telegramChannel);

        dispatcher.dispatch(notification, EVENT);

        verify(telegramChannel).send(CLIENT_ID, TELEGRAM, expectedMessage(), EVENT);
        verifyNoInteractions(emailChannel);
    }

    @Test
    void dispatch_shouldSkipSendAndKeepEventRecord_whenPreferredContactIsBlocked() {
        givenRecipient(
                new Recipient(CLIENT_ID, "Acme", Map.of(Channel.EMAIL, EMAIL, Channel.TELEGRAM, BLOCKED_TELEGRAM),
                        TELEGRAM_FOR_REJECTED));

        dispatcher.dispatch(notification, EVENT);

        verifyNoInteractions(channelRegistry, emailChannel, telegramChannel);
        verify(inboxRepository, never()).forget(any());
    }

    @Test
    void dispatch_shouldLogSkipWithEventAndClientId_whenPreferredContactIsBlocked(CapturedOutput output) {
        givenRecipient(new Recipient(CLIENT_ID, "Acme", Map.of(Channel.TELEGRAM, BLOCKED_TELEGRAM),
                TELEGRAM_FOR_REJECTED));

        dispatcher.dispatch(notification, EVENT);

        assertThat(output.getAll())
                .contains("NOTIFICATION_SKIPPED_UNDELIVERABLE_CONTACT")
                .contains(CLIENT_ID.toString())
                .contains(EVENT_ID.toString())
                .doesNotContain("NOTIFICATION_SENT");
    }

    @Test
    void dispatch_shouldThrowMissingContactAndForgetEvent_whenPreferredChannelHasNoContact() {
        givenRecipient(new Recipient(CLIENT_ID, "Acme", Map.of(Channel.EMAIL, EMAIL), TELEGRAM_FOR_REJECTED));

        assertThatThrownBy(() -> dispatcher.dispatch(notification, EVENT))
                .isInstanceOf(MissingContactException.class)
                .hasMessageContaining(CLIENT_ID.toString())
                .hasMessageContaining("TELEGRAM");

        verify(inboxRepository).forget(EVENT_ID);
        verifyNoInteractions(channelRegistry, emailChannel);
    }

    @Test
    void dispatch_shouldThrowRecipientNotFoundWithClientId_whenClientIsUnknown() {
        givenRecipientUnknown();

        assertThatThrownBy(() -> dispatcher.dispatch(notification, EVENT))
                .isInstanceOfSatisfying(RecipientNotFoundException.class,
                        failure -> assertThat(failure.clientId()).isEqualTo(CLIENT_ID))
                .hasMessageContaining(CLIENT_ID.toString());
    }

    @Test
    void dispatch_shouldLogSentWithClientAndEventIdButNoAddress_whenSent(CapturedOutput output) {
        givenRecipientKnown();

        dispatcher.dispatch(notification, EVENT);

        assertThat(output.getAll())
                .contains("NOTIFICATION_SENT")
                .contains(CLIENT_ID.toString())
                .contains(EVENT_ID.toString())
                .doesNotContain(ADDRESS);
    }

    @Test
    void dispatchIfRecipientKnown_shouldSendAndReturnTrue_whenRecipientExists() {
        givenRecipientKnown();

        var dispatched = dispatcher.dispatchIfRecipientKnown(notification, EVENT);

        assertThat(dispatched).isTrue();
        verify(emailChannel).send(CLIENT_ID, EMAIL, expectedMessage(), EVENT);
    }

    @Test
    void dispatchIfRecipientKnown_shouldSendNothingAndReturnFalse_whenRecipientMissing() {
        givenRecipientUnknown();

        var dispatched = dispatcher.dispatchIfRecipientKnown(notification, EVENT);

        assertThat(dispatched).isFalse();
        verifyNoInteractions(inboxRepository, channelRegistry, emailChannel);
    }

    @Test
    void dispatchIfRecipientKnown_shouldPropagateFailure_whenChannelFails() {
        givenRecipientKnown();
        var failure = new IllegalStateException("channel unavailable");
        doThrow(failure).when(emailChannel).send(any(), any(), any(), any());

        assertThatThrownBy(() -> dispatcher.dispatchIfRecipientKnown(notification, EVENT)).isSameAs(failure);
    }

    @Test
    void dispatch_shouldRecordEventThenSendThroughRecipientChannel_whenRecipientExists() {
        givenRecipientKnown();

        dispatcher.dispatch(notification, EVENT);

        var order = inOrder(inboxRepository, emailChannel);
        order.verify(inboxRepository).recordIfAbsent(EVENT_ID, "OrderRejected");
        order.verify(emailChannel).send(CLIENT_ID, EMAIL, expectedMessage(), EVENT);
    }

    @Test
    void dispatch_shouldSkipSend_whenEventAlreadyRecorded() {
        givenRecipientKnownAndEventDuplicate();

        dispatcher.dispatch(notification, EVENT);

        verifyNoInteractions(channelRegistry, emailChannel);
    }

    @Test
    void dispatch_shouldLogDuplicateWithEventIdAndType_whenEventAlreadyRecorded(CapturedOutput output) {
        givenRecipientKnownAndEventDuplicate();

        dispatcher.dispatch(notification, EVENT);

        assertThat(output.getAll())
                .contains("EVENT_DUPLICATE_SKIPPED")
                .contains(EVENT_ID.toString())
                .contains("OrderRejected")
                .doesNotContain("NOTIFICATION_SENT");
    }

    @Test
    void dispatch_shouldNotRecordOrSend_whenRecipientMissing() {
        givenRecipientUnknown();

        catchThrowable(() -> dispatcher.dispatch(notification, EVENT));

        verifyNoInteractions(inboxRepository, channelRegistry, emailChannel);
    }

    @Test
    void dispatch_shouldKeepEventRecord_whenSendSucceeds() {
        givenRecipientKnown();

        dispatcher.dispatch(notification, EVENT);

        verify(inboxRepository, never()).forget(any());
    }

    @Test
    void dispatch_shouldForgetEventAndRethrow_whenSendFails() {
        givenRecipientKnown();
        var failure = new IllegalStateException("channel unavailable");
        doThrow(failure).when(emailChannel).send(any(), any(), any(), any());

        assertThatThrownBy(() -> dispatcher.dispatch(notification, EVENT)).isSameAs(failure);

        verify(inboxRepository).forget(EVENT_ID);
    }

    @Test
    void dispatch_shouldRethrowSendFailureWithForgetFailureSuppressed_whenForgetFails() {
        var failures = givenSendAndForgetFail();

        assertThatThrownBy(() -> dispatcher.dispatch(notification, EVENT))
                .isSameAs(failures.send())
                .hasSuppressedException(failures.forget());
    }

    @Test
    void dispatch_shouldForgetEventAndRethrowSameError_whenChannelThrowsError() {
        givenRecipientKnown();
        var failure = new AssertionError("channel crashed");
        doThrow(failure).when(emailChannel).send(any(), any(), any(), any());

        assertThatThrownBy(() -> dispatcher.dispatch(notification, EVENT)).isSameAs(failure);

        verify(inboxRepository).forget(EVENT_ID);
    }

    @Test
    void dispatch_shouldRethrowErrorWithForgetFailureSuppressed_whenChannelThrowsErrorAndForgetFails() {
        givenRecipientKnown();
        var failure = new AssertionError("channel crashed");
        var forgetFailure = new IllegalStateException("table unavailable");
        doThrow(failure).when(emailChannel).send(any(), any(), any(), any());
        doThrow(forgetFailure).when(inboxRepository).forget(EVENT_ID);

        assertThatThrownBy(() -> dispatcher.dispatch(notification, EVENT))
                .isSameAs(failure)
                .hasSuppressedException(forgetFailure);
    }

    @Test
    void dispatch_shouldLogInboxForgetFailedWithEventId_whenForgetFails(CapturedOutput output) {
        givenSendAndForgetFail();

        catchThrowable(() -> dispatcher.dispatch(notification, EVENT));

        assertThat(output.getAll())
                .contains("INBOX_FORGET_FAILED")
                .contains(EVENT_ID.toString())
                .contains("table unavailable");
    }

    @Test
    void dispatchIfRecipientKnown_shouldReturnTrueWithoutSending_whenEventAlreadyRecorded() {
        givenRecipientKnownAndEventDuplicate();

        var dispatched = dispatcher.dispatchIfRecipientKnown(notification, EVENT);

        assertThat(dispatched).isTrue();
        verifyNoInteractions(emailChannel);
    }

    private void givenRecipientKnown() {
        givenRecipient(RECIPIENT);
        when(channelRegistry.channelFor(Channel.EMAIL)).thenReturn(emailChannel);
    }

    private void givenRecipient(Recipient recipient) {
        when(recipientRepository.findByClientId(CLIENT_ID)).thenReturn(Optional.of(recipient));
    }

    private void givenRecipientKnownAndEventDuplicate() {
        when(recipientRepository.findByClientId(CLIENT_ID)).thenReturn(Optional.of(RECIPIENT));
        when(inboxRepository.recordIfAbsent(EVENT_ID, "OrderRejected")).thenReturn(false);
    }

    private Failures givenSendAndForgetFail() {
        givenRecipientKnown();
        var failures = new Failures(new IllegalStateException("channel unavailable"),
                new IllegalStateException("table unavailable"));
        doThrow(failures.send()).when(emailChannel).send(any(), any(), any(), any());
        doThrow(failures.forget()).when(inboxRepository).forget(EVENT_ID);
        return failures;
    }

    private record Failures(RuntimeException send, RuntimeException forget) {}

    private void givenRecipientUnknown() {
        when(recipientRepository.findByClientId(CLIENT_ID)).thenReturn(Optional.empty());
    }

    private NotificationMessage expectedMessage() {
        return notification.compose(texts);
    }
}
