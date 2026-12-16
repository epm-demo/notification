package com.platform.notification.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.platform.notification.support.FakeTelegram.Reply;
import com.platform.notification.support.IntegrationTest;
import com.platform.notification.support.LogLines;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class TelegramPollingIT extends IntegrationTest {

    private static final String TOKEN = "777888999:FAKE-poll-token";
    private static final Duration MIN_CONFLICT_PAUSE = Duration.ofMillis(1_500);
    private static final Duration BACKOFF_TIMEOUT = Duration.ofSeconds(30);
    private static final Reply POLL_CONFLICT = Reply.error(409,
            "Conflict: terminated by other getUpdates request; make sure that only one bot instance is running");

    @Autowired
    private TelegramBot telegramBot;

    @Autowired
    private TelegramUpdatePoller poller;

    @Test
    void poll_shouldConfirmUpdate_whenPollingAgain() {
        turnTelegramOn(TOKEN);

        var updateId = telegram.pushPrivateMessage(42, "hello");

        await().atMost(DELIVERY_TIMEOUT).until(() -> polledFrom(updateId + 1));
    }

    @Test
    void poll_shouldStartFromZero_whenPollerRestarts() {
        turnTelegramOn(TOKEN);
        var updateId = telegram.pushPrivateMessage(42, "hello");
        await().atMost(DELIVERY_TIMEOUT).until(() -> polledFrom(updateId + 1));
        botSecret.delete();
        refreshBotToken();
        telegram.reset();

        turnTelegramOn(TOKEN);

        await().until(() -> !telegram.calls("getUpdates").isEmpty());
        assertThat(telegram.calls("getUpdates").getFirst().body()).contains("\"offset\":0");
    }

    @Test
    void poll_shouldBackOffAndRecover_whenAnotherConsumerHoldsTheBot(CapturedOutput output) {
        telegram.script("getUpdates", POLL_CONFLICT, POLL_CONFLICT);

        turnTelegramOn(TOKEN);

        await().atMost(BACKOFF_TIMEOUT).until(() -> telegram.calls("getUpdates").size() >= 3);
        var calls = telegram.calls("getUpdates");
        assertThat(Duration.between(calls.get(0).at(), calls.get(1).at())).isGreaterThan(MIN_CONFLICT_PAUSE);
        assertThat(Duration.between(calls.get(1).at(), calls.get(2).at()))
                .isGreaterThan(MIN_CONFLICT_PAUSE.multipliedBy(2));
        await().until(() -> !LogLines.withEvent(output, "TELEGRAM_POLL_RECOVERED").isEmpty());
        assertThat(LogLines.withEvent(output, "TELEGRAM_POLL_CONFLICT")).hasSize(1);
        assertThat(LogLines.atErrorLevel(output)).isEmpty();
    }

    @Test
    void poll_shouldStopAndKeepSending_whenWebhookIsSet(CapturedOutput output) {
        telegram.script("getUpdates",
                Reply.error(409, "Conflict: can't use getUpdates method while webhook is active"));

        turnTelegramOn(TOKEN);

        await().until(() -> !poller.isPolling());
        assertThat(telegramBot.isActive()).isTrue();
        assertThat(LogLines.withEvent(output, "TELEGRAM_POLL_WEBHOOK_ACTIVE")).hasSize(1);
    }

    @Test
    void poll_shouldDeactivateBot_whenTokenRevokedWhilePolling() {
        telegram.script("getUpdates", Reply.error(401, "Unauthorized"));

        turnTelegramOn(TOKEN);

        await().until(() -> !telegramBot.isActive());
        assertThat(poller.isPolling()).isFalse();
    }

    @Test
    void poll_shouldRetryAndWarnOnce_whenTelegramFails(CapturedOutput output) {
        telegram.script("getUpdates", Reply.error(500, "Internal Server Error"), Reply.error(502, "Bad Gateway"));

        turnTelegramOn(TOKEN);

        await().atMost(BACKOFF_TIMEOUT).until(() -> !LogLines.withEvent(output, "TELEGRAM_POLL_RECOVERED").isEmpty());
        assertThat(LogLines.withEvent(output, "TELEGRAM_POLL_FAILING")).hasSize(1);
        assertThat(LogLines.atErrorLevel(output)).isEmpty();
    }

    @Test
    void poll_shouldWaitRetryAfter_whenRateLimited() {
        telegram.script("getUpdates", Reply.rateLimited(1));

        turnTelegramOn(TOKEN);

        await().until(() -> telegram.calls("getUpdates").size() >= 2);
        var calls = telegram.calls("getUpdates");
        assertThat(Duration.between(calls.get(0).at(), calls.get(1).at()))
                .isGreaterThanOrEqualTo(Duration.ofMillis(900));
        assertThat(Optional.of(telegramBot.isActive())).contains(true);
    }

    private boolean polledFrom(long offset) {
        return telegram.calls("getUpdates").stream().anyMatch(call -> call.body().contains("\"offset\":" + offset));
    }
}
