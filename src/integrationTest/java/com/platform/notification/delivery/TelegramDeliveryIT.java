package com.platform.notification.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.telegram.LinkStatus;
import com.platform.notification.entities.telegram.TelegramLink;
import com.platform.notification.repositories.PreferencesRepository;
import com.platform.notification.repositories.TelegramLinkRepository;
import com.platform.notification.service.notification.NotificationKind;
import com.platform.notification.support.EventMessages;
import com.platform.notification.support.FakeTelegram.Reply;
import com.platform.notification.support.IntegrationTest;
import com.platform.notification.support.LogLines;
import java.time.Instant;
import java.util.EnumMap;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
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

    @Test
    void consume_shouldSendByTelegram_whenTelegramPreferredAndReady() {
        var client = telegramClient();
        turnTelegramOn(TOKEN);

        bus.publish("ReportReady",
                EventMessages.envelope("ReportReady", EventMessages.reportReadyPayload(client.id())));

        await().atMost(DELIVERY_TIMEOUT).until(() -> !telegram.calls("sendMessage").isEmpty());
        assertThat(telegram.calls("sendMessage").getFirst().body()).contains("\"chat_id\":" + client.chatId());
        awaitNotificationQueueDrained();
        assertThat(emails.sentTo(client.address())).isEmpty();
    }

    @Test
    void consume_shouldFallBackToEmailAndMarkBlocked_whenUserBlockedTheBot(CapturedOutput output) {
        var client = telegramClient();
        turnTelegramOn(TOKEN);
        telegram.script("sendMessage", Reply.error(403, "Forbidden: bot was blocked by the user"));

        bus.publish("ReportReady",
                EventMessages.envelope("ReportReady", EventMessages.reportReadyPayload(client.id())));

        awaitEmailTo(client.address());
        assertThat(telegramLinks.find(UUID.fromString(client.id()))).get()
                .extracting(TelegramLink::status)
                .isEqualTo(LinkStatus.BLOCKED);
        assertThat(LogLines.withEvent(output, "TELEGRAM_FALLBACK_TO_EMAIL")).hasSize(1);
    }

    @Test
    void consume_shouldFallBackToEmailAndKeepLink_whenTelegramFails() {
        var client = telegramClient();
        turnTelegramOn(TOKEN);
        telegram.script("sendMessage", Reply.error(500, "Internal Server Error"));

        bus.publish("ReportReady",
                EventMessages.envelope("ReportReady", EventMessages.reportReadyPayload(client.id())));

        awaitEmailTo(client.address());
        assertThat(telegramLinks.find(UUID.fromString(client.id()))).get()
                .extracting(TelegramLink::status)
                .isEqualTo(LinkStatus.LINKED);
    }

    @Test
    void consume_shouldRetryOnce_whenBrieflyRateLimited() {
        var client = telegramClient();
        turnTelegramOn(TOKEN);
        telegram.script("sendMessage", Reply.rateLimited(1));

        bus.publish("ReportReady",
                EventMessages.envelope("ReportReady", EventMessages.reportReadyPayload(client.id())));

        await().atMost(DELIVERY_TIMEOUT).until(() -> telegram.calls("sendMessage").size() == 2);
        awaitNotificationQueueDrained();
        assertThat(emails.sentTo(client.address())).isEmpty();
    }

    @Test
    void consume_shouldSendEmail_whenTelegramPreferredButBotOff() {
        var client = telegramClient();

        bus.publish("ReportReady",
                EventMessages.envelope("ReportReady", EventMessages.reportReadyPayload(client.id())));

        awaitEmailTo(client.address());
        assertThat(telegram.calls("sendMessage")).isEmpty();
    }

    private TelegramClient telegramClient() {
        var clientId = UUID.randomUUID();
        var address = EventMessages.uniqueAddress(clientId.toString());
        var chatId = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE / 2);
        putEmailRecipient(clientId.toString(), address);
        telegramLinks.save(new TelegramLink(clientId, chatId, "Jane Doe", LinkStatus.LINKED, Instant.now()));
        var choices = new EnumMap<NotificationKind, Channel>(NotificationKind.class);
        choices.put(NotificationKind.ORDER_ACCEPTED, Channel.EMAIL);
        choices.put(NotificationKind.ORDER_REJECTED, Channel.EMAIL);
        choices.put(NotificationKind.REPORT_READY, Channel.TELEGRAM);
        preferences.save(clientId, choices, Instant.now());
        return new TelegramClient(clientId.toString(), address, chatId);
    }

    private record TelegramClient(String id, String address, long chatId) {}
}
