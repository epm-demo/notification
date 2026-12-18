package com.platform.notification.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.recipient.NotificationPreferences;
import com.platform.notification.entities.recipient.TelegramContact;
import com.platform.notification.entities.telegram.LinkStatus;
import com.platform.notification.repositories.PreferencesRepository;
import com.platform.notification.repositories.TelegramLinkRepository;
import com.platform.notification.service.notification.NotificationKind;
import com.platform.notification.support.EventMessages;
import com.platform.notification.support.FakeTelegram.Reply;
import com.platform.notification.support.IntegrationTest;
import com.platform.notification.support.LogLines;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class TelegramDeliveryIT extends IntegrationTest {

    private static final String TOKEN = "123123123:FAKE-delivery-token";

    @Autowired
    private PreferencesRepository preferences;

    @Autowired
    private TelegramLinkRepository telegramLinks;

    @Autowired
    private CircuitBreaker telegramCircuitBreaker;

    @AfterEach
    void closeCircuit() {
        telegramCircuitBreaker.reset();
    }

    @Test
    void consume_shouldSendByTelegram_whenTelegramPreferredAndLinked() {
        var client = linkedTelegramClient();
        turnTelegramOn(TOKEN);

        publishReportReady(client);

        await().atMost(DELIVERY_TIMEOUT).until(() -> !telegram.calls("sendMessage").isEmpty());
        assertThat(telegram.calls("sendMessage").getFirst().body()).contains("\"chat_id\":" + client.chatId());
        assertNothingEmailedOnceDrained(client);
    }

    @Test
    void consume_shouldMarkChatBlockedAndSkipRedelivery_whenUserBlockedTheBot() {
        var client = linkedTelegramClient();
        turnTelegramOn(TOKEN);
        telegram.script("sendMessage", Reply.error(403, "Forbidden: bot was blocked by the user"));

        publishReportReady(client);

        await().atMost(DELIVERY_TIMEOUT)
                .until(() -> telegramLinks.find(client.id())
                        .filter(contact -> contact.status() == LinkStatus.BLOCKED)
                        .isPresent());
        assertNothingEmailedOnceDrained(client);
        assertThat(telegram.calls("sendMessage")).hasSize(1);
    }

    @Test
    void consume_shouldAcknowledgeWithoutCallingTelegramOrEmail_whenChatIsBlocked() {
        var client = telegramClient();
        telegramLinks.save(client.id(), new TelegramContact(client.chatId(), "Jane Doe", LinkStatus.BLOCKED,
                Instant.now()));
        turnTelegramOn(TOKEN);

        publishReportReady(client);

        assertNothingEmailedOnceDrained(client);
        assertThat(telegram.calls("sendMessage")).isEmpty();
    }

    @Test
    void consume_shouldRedeliverWithoutEmail_whenBotIsOff(CapturedOutput output) {
        var client = linkedTelegramClient();

        publishReportReady(client);
        awaitRepeatedFailure(output, "Telegram is not active");
        turnTelegramOn(TOKEN);

        await().atMost(DELIVERY_TIMEOUT).until(() -> !telegram.calls("sendMessage").isEmpty());
        assertNothingEmailedOnceDrained(client);
    }

    @Test
    void consume_shouldRedeliverWithoutEmail_whenPreferredTelegramIsNotLinked(CapturedOutput output) {
        var client = telegramClient();
        turnTelegramOn(TOKEN);

        publishReportReady(client);
        awaitRepeatedFailure(output, "MissingContactException");
        linkChat(client);

        await().atMost(DELIVERY_TIMEOUT).until(() -> !telegram.calls("sendMessage").isEmpty());
        assertNothingEmailedOnceDrained(client);
    }

    @Test
    void consume_shouldRedeliverWithoutCallingTelegramOrEmail_whenCircuitIsOpen(CapturedOutput output) {
        var client = linkedTelegramClient();
        turnTelegramOn(TOKEN);
        telegramCircuitBreaker.transitionToForcedOpenState();

        publishReportReady(client);
        awaitRepeatedFailure(output, "CallNotPermittedException");
        var callsWhileOpen = telegram.calls("sendMessage").size();
        telegramCircuitBreaker.transitionToClosedState();

        await().atMost(DELIVERY_TIMEOUT).until(() -> !telegram.calls("sendMessage").isEmpty());
        assertThat(callsWhileOpen).isZero();
        assertNothingEmailedOnceDrained(client);
    }

    @Test
    void consume_shouldAcknowledgeBlockedChatWithoutCallingTelegram_whenCircuitIsOpen() {
        var client = telegramClient();
        telegramLinks.save(client.id(), new TelegramContact(client.chatId(), "Jane Doe", LinkStatus.BLOCKED,
                Instant.now()));
        turnTelegramOn(TOKEN);
        telegramCircuitBreaker.transitionToForcedOpenState();

        publishReportReady(client);

        assertNothingEmailedOnceDrained(client);
        assertThat(telegram.calls("sendMessage")).isEmpty();
    }

    private void publishReportReady(TelegramClient client) {
        bus.publish("ReportReady",
                EventMessages.envelope("ReportReady", EventMessages.reportReadyPayload(client.id().toString())));
    }

    private void awaitRepeatedFailure(CapturedOutput output, String cause) {
        await().atMost(DELIVERY_TIMEOUT)
                .until(() -> LogLines.withEvent(output, "QUEUE_MESSAGE_FAILED")
                        .stream()
                        .filter(line -> line.contains(cause))
                        .count() >= 2);
    }

    private void assertNothingEmailedOnceDrained(TelegramClient client) {
        awaitNotificationQueueDrained();
        assertThat(emails.sentTo(client.address())).isEmpty();
    }

    private TelegramClient linkedTelegramClient() {
        var client = telegramClient();
        linkChat(client);
        return client;
    }

    private TelegramClient telegramClient() {
        var clientId = UUID.randomUUID();
        var address = EventMessages.uniqueAddress(clientId.toString());
        putEmailRecipient(clientId.toString(), address);
        preferences.save(clientId,
                new NotificationPreferences(Map.of(NotificationKind.REPORT_READY, Channel.TELEGRAM)));
        return new TelegramClient(clientId, address, ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE / 2));
    }

    private void linkChat(TelegramClient client) {
        telegramLinks.save(client.id(), new TelegramContact(client.chatId(), "Jane Doe", LinkStatus.LINKED,
                Instant.now()));
    }

    private record TelegramClient(UUID id, String address, long chatId) {}
}
