package com.platform.notification.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.notification.telegram.TelegramTransportException.FailureKind;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import software.amazon.awssdk.core.exception.SdkClientException;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class TelegramTokenWatcherTest {

    private static final BotToken TOKEN = new BotToken("123456789:AAH-fake_first");
    private static final BotToken CHANGED_TOKEN = new BotToken("987654321:AAH-fake_second");

    @Mock
    private BotTokenSource tokenSource;

    @Mock
    private TelegramBotApi botApi;

    @Mock
    private TelegramUpdatePoller poller;

    private final TelegramBot telegramBot = new TelegramBot();

    private TelegramTokenWatcher watcher;

    @BeforeEach
    void setUp() {
        watcher = new TelegramTokenWatcher(tokenSource, botApi, telegramBot, poller);
    }

    @Test
    void refresh_shouldActivateAndStartPoller_whenTokenAppears() {
        givenTokens(Optional.of(TOKEN));
        when(botApi.getMe(TOKEN)).thenReturn("epm_bot");

        watcher.refresh();

        var expected = new ActiveBot(TOKEN, "epm_bot");
        assertThat(telegramBot.active()).contains(expected);
        verify(poller).start(expected);
    }

    @Test
    void refresh_shouldDoNothing_whenTokenUnchanged() {
        givenTokens(Optional.of(TOKEN), Optional.of(TOKEN));
        when(botApi.getMe(TOKEN)).thenReturn("epm_bot");

        watcher.refresh();
        watcher.refresh();

        verify(botApi, times(1)).getMe(TOKEN);
        verify(poller, times(1)).start(any());
    }

    @Test
    void refresh_shouldRestartWithNewToken_whenTokenChanges() {
        givenTokens(Optional.of(TOKEN), Optional.of(CHANGED_TOKEN));
        when(botApi.getMe(TOKEN)).thenReturn("epm_bot");
        when(botApi.getMe(CHANGED_TOKEN)).thenReturn("epm_bot");

        watcher.refresh();
        watcher.refresh();

        verify(poller, times(2)).stop();
        verify(poller).start(new ActiveBot(CHANGED_TOKEN, "epm_bot"));
        assertThat(telegramBot.active()).get().extracting(ActiveBot::token).isEqualTo(CHANGED_TOKEN);
    }

    @Test
    void refresh_shouldDeactivateAndLogAbsentOnce_whenTokenRemoved(CapturedOutput output) {
        givenTokens(Optional.of(TOKEN), Optional.empty(), Optional.empty());
        when(botApi.getMe(TOKEN)).thenReturn("epm_bot");

        watcher.refresh();
        watcher.refresh();
        watcher.refresh();

        assertThat(telegramBot.isActive()).isFalse();
        assertThat(linesWith(output, "TELEGRAM_TOKEN_ABSENT")).singleElement()
                .satisfies(line -> assertThat(line).contains("INFO"));
    }

    @Test
    void refresh_shouldLogAbsentAgain_whenTokenReturnsAndDisappears(CapturedOutput output) {
        givenTokens(Optional.empty(), Optional.of(TOKEN), Optional.empty());
        when(botApi.getMe(TOKEN)).thenReturn("epm_bot");

        watcher.refresh();
        watcher.refresh();
        watcher.refresh();

        assertThat(linesWith(output, "TELEGRAM_TOKEN_ABSENT")).hasSize(2);
    }

    @Test
    void refresh_shouldKeepStateAndWarnOnce_whenSecretUnreadable(CapturedOutput output) {
        var unreadable = new TokenUnreadableException("epm-demo/telegram-bot-token", SdkClientException.create("down"));
        when(tokenSource.read()).thenReturn(Optional.of(TOKEN)).thenThrow(unreadable).thenThrow(unreadable);
        when(botApi.getMe(TOKEN)).thenReturn("epm_bot");

        watcher.refresh();
        watcher.refresh();
        watcher.refresh();

        assertThat(telegramBot.isActive()).isTrue();
        verify(poller, times(1)).stop();
        assertThat(linesWith(output, "TELEGRAM_TOKEN_UNREADABLE")).singleElement()
                .satisfies(line -> assertThat(line).contains("WARN").contains("SdkClientException"));
    }

    @Test
    void refresh_shouldWarnUnreadableAgain_whenReadSucceededBetweenFailures(CapturedOutput output) {
        var unreadable = new TokenUnreadableException("epm-demo/telegram-bot-token", SdkClientException.create("down"));
        when(tokenSource.read()).thenThrow(unreadable).thenReturn(Optional.empty()).thenThrow(unreadable);

        watcher.refresh();
        watcher.refresh();
        watcher.refresh();

        assertThat(linesWith(output, "TELEGRAM_TOKEN_UNREADABLE")).hasSize(2);
    }

    @Test
    void refresh_shouldStayInactiveAndNotRetry_whenTelegramRejectsToken(CapturedOutput output) {
        givenTokens(Optional.of(TOKEN), Optional.of(TOKEN));
        when(botApi.getMe(TOKEN)).thenThrow(new TelegramApiException("getMe", 401, "Unauthorized", 0));

        watcher.refresh();
        watcher.refresh();

        assertThat(telegramBot.isActive()).isFalse();
        verify(botApi, times(1)).getMe(TOKEN);
        verify(poller, never()).start(any());
        assertThat(linesWith(output, "TELEGRAM_TOKEN_REJECTED")).hasSize(1);
    }

    @Test
    void refresh_shouldRetryActivationAndWarnOnce_whenGetMeFailsTemporarily(CapturedOutput output) {
        givenTokens(Optional.of(TOKEN), Optional.of(TOKEN), Optional.of(TOKEN));
        when(botApi.getMe(TOKEN))
                .thenThrow(new TelegramApiException("getMe", 502, "Bad Gateway", 0))
                .thenThrow(new TelegramTransportException("getMe", FailureKind.TIMEOUT, "timed out"))
                .thenReturn("epm_bot");

        watcher.refresh();
        watcher.refresh();
        watcher.refresh();

        assertThat(telegramBot.isActive()).isTrue();
        assertThat(linesWith(output, "TELEGRAM_ACTIVATION_FAILED")).hasSize(1);
    }

    @Test
    void refresh_shouldWarnAgain_whenActivationFailsAfterSuccess(CapturedOutput output) {
        givenTokens(Optional.of(TOKEN), Optional.of(CHANGED_TOKEN), Optional.of(TOKEN));
        when(botApi.getMe(TOKEN)).thenThrow(new TelegramApiException("getMe", 500, "Internal", 0));
        when(botApi.getMe(CHANGED_TOKEN)).thenReturn("epm_bot");

        watcher.refresh();
        watcher.refresh();
        watcher.refresh();

        assertThat(telegramBot.isActive()).isFalse();
        assertThat(linesWith(output, "TELEGRAM_ACTIVATION_FAILED")).hasSize(2);
    }

    @Test
    void refresh_shouldNeverLogError_whenEveryFailureHappens(CapturedOutput output) {
        var unreadable = new TokenUnreadableException("epm-demo/telegram-bot-token", SdkClientException.create("down"));
        when(tokenSource.read()).thenThrow(unreadable).thenReturn(Optional.empty()).thenReturn(Optional.of(TOKEN));
        when(botApi.getMe(TOKEN)).thenThrow(new TelegramApiException("getMe", 404, "Not Found", 0));

        watcher.refresh();
        watcher.refresh();
        watcher.refresh();

        assertThat(output.getAll()).doesNotContain("ERROR").doesNotContain("AAH-fake_first");
    }

    @SafeVarargs
    private void givenTokens(Optional<BotToken>... tokens) {
        var stubbing = when(tokenSource.read()).thenReturn(tokens[0]);
        for (var index = 1; index < tokens.length; index++) {
            stubbing = stubbing.thenReturn(tokens[index]);
        }
    }

    private static List<String> linesWith(CapturedOutput output, String event) {
        return output.getAll().lines().filter(line -> line.contains(event)).toList();
    }
}
