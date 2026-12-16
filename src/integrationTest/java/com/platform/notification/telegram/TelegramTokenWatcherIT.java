package com.platform.notification.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.platform.notification.support.FakeTelegram.Reply;
import com.platform.notification.support.IntegrationTest;
import com.platform.notification.support.LogLines;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class TelegramTokenWatcherIT extends IntegrationTest {

    private static final String TOKEN = "111222333:FAKE-first-token";
    private static final String CHANGED_TOKEN = "444555666:FAKE-second-token";

    @Autowired
    private TelegramBot telegramBot;

    @Autowired
    private TelegramUpdatePoller poller;

    @Test
    void refresh_shouldActivateAndPoll_whenSecretPresent(CapturedOutput output) {
        turnTelegramOn(TOKEN);

        assertThat(telegramBot.active()).get().extracting(ActiveBot::username).isEqualTo("epm_test_bot");
        assertThat(poller.isPolling()).isTrue();
        await().until(() -> !telegram.calls("getUpdates").isEmpty());
        assertThat(LogLines.withEvent(output, "TELEGRAM_ACTIVE")).singleElement()
                .satisfies(line -> assertThat(line).contains("\"level\":\"INFO\"").contains("@epm_test_bot"));
    }

    @Test
    void refresh_shouldNotCallGetMeAgain_whenTokenUnchanged() {
        turnTelegramOn(TOKEN);

        refreshBotToken();

        assertThat(telegram.calls("getMe")).hasSize(1);
    }

    @Test
    void refresh_shouldRestartPollerWithNewToken_whenTokenChanged() {
        turnTelegramOn(TOKEN);
        await().until(() -> !telegram.calls("getUpdates").isEmpty());

        turnTelegramOn(CHANGED_TOKEN);

        assertThat(telegram.calls("getMe").getLast().path()).isEqualTo("/bot" + CHANGED_TOKEN + "/getMe");
        var callsAfterChange = telegram.calls("getUpdates").size();
        await().until(() -> telegram.calls("getUpdates").size() > callsAfterChange);
        assertThat(telegram.calls("getUpdates").getLast().path()).isEqualTo("/bot" + CHANGED_TOKEN + "/getUpdates");
    }

    @Test
    void refresh_shouldDeactivateAndLogOnce_whenSecretRemoved(CapturedOutput output) {
        turnTelegramOn(TOKEN);

        botSecret.delete();
        refreshBotToken();
        refreshBotToken();

        assertThat(telegramBot.isActive()).isFalse();
        assertThat(poller.isPolling()).isFalse();
        assertThat(LogLines.withEvent(output, "TELEGRAM_TOKEN_ABSENT")).singleElement()
                .satisfies(line -> assertThat(line).contains("\"level\":\"INFO\""));
        assertThat(LogLines.atErrorLevel(output)).isEmpty();
    }

    @Test
    void refresh_shouldTreatAsAbsent_whenSecretIsWhitespace(CapturedOutput output) {
        turnTelegramOn(TOKEN);

        turnTelegramOn("  \n\t ");

        assertThat(telegramBot.isActive()).isFalse();
        assertThat(LogLines.withEvent(output, "TELEGRAM_TOKEN_ABSENT")).hasSize(1);
    }

    @Test
    void refresh_shouldTrimToken_whenSecretHasSurroundingWhitespace() {
        turnTelegramOn("\n " + TOKEN + " \n");

        assertThat(telegram.calls("getMe").getLast().path()).isEqualTo("/bot" + TOKEN + "/getMe");
    }

    @Test
    void refresh_shouldStayInactiveAndWarnOnce_whenTelegramRejectsToken(CapturedOutput output) {
        telegram.script("getMe", Reply.error(401, "Unauthorized"));

        turnTelegramOn(TOKEN);
        refreshBotToken();

        assertThat(telegramBot.isActive()).isFalse();
        assertThat(telegram.calls("getMe")).hasSize(1);
        assertThat(LogLines.withEvent(output, "TELEGRAM_TOKEN_REJECTED")).singleElement()
                .satisfies(line -> assertThat(line).contains("\"level\":\"WARN\""));
    }

    @Test
    void refresh_shouldRetryActivation_whenGetMeFailedTemporarily(CapturedOutput output) {
        telegram.script("getMe", Reply.error(502, "Bad Gateway"));
        turnTelegramOn(TOKEN);
        assertThat(telegramBot.isActive()).isFalse();

        refreshBotToken();

        assertThat(telegramBot.isActive()).isTrue();
        assertThat(LogLines.withEvent(output, "TELEGRAM_ACTIVATION_FAILED")).hasSize(1);
        assertThat(LogLines.atErrorLevel(output)).isEmpty();
    }
}
