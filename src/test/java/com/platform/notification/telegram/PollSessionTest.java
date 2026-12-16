package com.platform.notification.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.notification.support.MutableClock;
import com.platform.notification.telegram.TelegramTransportException.FailureKind;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class PollSessionTest {

    private static final BotToken TOKEN = new BotToken("123456789:AAH-fake_Token");
    private static final ActiveBot BOT = new ActiveBot(TOKEN, "epm_bot");
    private static final IncomingMessage FIRST = new IncomingMessage(1, "Jane", "ABCD-1234");
    private static final IncomingMessage SECOND = new IncomingMessage(2, "John", "/start");

    @Mock
    private TelegramBotApi botApi;

    @Mock
    private IncomingMessageHandler messageHandler;

    @Mock
    private TelegramBot telegramBot;

    private PollSession session;

    @BeforeEach
    void setUp() {
        var collaborators = new PollCollaborators(botApi, messageHandler, telegramBot);
        session = new PollSession(BOT, collaborators, new PollBackoff(new MutableClock(Instant.EPOCH)));
    }

    @Test
    void pollOnce_shouldStartFromZero_whenSessionIsNew() {
        when(botApi.getUpdates(TOKEN, 0)).thenReturn(new UpdateBatch(0, List.of()));

        assertThat(session.pollOnce()).isEqualTo(PollStep.continueAfter(Duration.ZERO));
    }

    @Test
    void pollOnce_shouldHandleEveryMessageAndConfirmThem_whenBatchReceived() {
        when(botApi.getUpdates(TOKEN, 0)).thenReturn(new UpdateBatch(12, List.of(FIRST, SECOND)));
        when(botApi.getUpdates(TOKEN, 12)).thenReturn(new UpdateBatch(12, List.of()));

        session.pollOnce();
        session.pollOnce();

        verify(messageHandler).handle(BOT, FIRST);
        verify(messageHandler).handle(BOT, SECOND);
        verify(botApi).getUpdates(TOKEN, 12);
    }

    @Test
    void pollOnce_shouldKeepOffset_whenTelegramReturnsLowerOffset() {
        when(botApi.getUpdates(TOKEN, 0)).thenReturn(new UpdateBatch(12, List.of()));
        when(botApi.getUpdates(TOKEN, 12)).thenReturn(new UpdateBatch(3, List.of()));

        session.pollOnce();
        session.pollOnce();
        session.pollOnce();

        verify(botApi, times(2)).getUpdates(TOKEN, 12);
    }

    @Test
    void pollOnce_shouldSkipFailingMessageAndAdvance_whenHandlerThrows(CapturedOutput output) {
        when(botApi.getUpdates(TOKEN, 0)).thenReturn(new UpdateBatch(12, List.of(FIRST, SECOND)));
        when(botApi.getUpdates(TOKEN, 12)).thenReturn(new UpdateBatch(12, List.of()));
        doThrow(new IllegalStateException("table down")).when(messageHandler).handle(BOT, FIRST);

        var step = session.pollOnce();
        session.pollOnce();

        assertThat(step.shouldContinue()).isTrue();
        verify(messageHandler).handle(BOT, SECOND);
        verify(botApi).getUpdates(TOKEN, 12);
        assertThat(output.getAll()).contains("TELEGRAM_UPDATE_FAILED")
                .contains("IllegalStateException")
                .doesNotContain("ABCD-1234");
    }

    @Test
    void pollOnce_shouldStop_whenWebhookIsSet() {
        givenPollFails(new TelegramApiException("getUpdates", 409,
                "Conflict: can't use getUpdates while webhook is active", 0));

        assertThat(session.pollOnce().shouldContinue()).isFalse();
        verify(telegramBot, never()).deactivateIfCurrent(any());
    }

    @Test
    void pollOnce_shouldDeactivateAndStop_whenTokenRejected() {
        givenPollFails(new TelegramApiException("getUpdates", 401, "Unauthorized", 0));

        assertThat(session.pollOnce().shouldContinue()).isFalse();
        verify(telegramBot).deactivateIfCurrent(BOT);
    }

    @Test
    void pollOnce_shouldBackOff_whenAnotherConsumerPolls() {
        givenPollFails(
                new TelegramApiException("getUpdates", 409, "Conflict: terminated by other getUpdates request", 0));

        var step = session.pollOnce();

        assertThat(step.shouldContinue()).isTrue();
        assertThat(step.pause()).isBetween(Duration.ofMillis(1_600), Duration.ofMillis(2_400));
    }

    @Test
    void pollOnce_shouldWaitRetryAfter_whenRateLimited() {
        givenPollFails(new TelegramApiException("getUpdates", 429, "Too Many Requests", 5));

        assertThat(session.pollOnce()).isEqualTo(PollStep.continueAfter(Duration.ofSeconds(5)));
    }

    @Test
    void pollOnce_shouldBackOff_whenTelegramFails() {
        givenPollFails(new TelegramApiException("getUpdates", 502, "Bad Gateway", 0));

        assertThat(session.pollOnce()).isEqualTo(PollStep.continueAfter(Duration.ofSeconds(1)));
    }

    @Test
    void pollOnce_shouldBackOff_whenConnectionFails() {
        givenPollFails(new TelegramTransportException("getUpdates", FailureKind.CONNECTION, "ConnectException"));

        assertThat(session.pollOnce()).isEqualTo(PollStep.continueAfter(Duration.ofSeconds(1)));
    }

    @Test
    void pollOnce_shouldStop_whenInterrupted() {
        givenPollFails(new TelegramTransportException("getUpdates", FailureKind.INTERRUPTED, ""));

        assertThat(session.pollOnce()).isEqualTo(PollStep.stop());
    }

    @Test
    void pollOnce_shouldBackOff_whenUnexpectedFailure() {
        givenPollFails(new IllegalStateException("unexpected"));

        assertThat(session.pollOnce()).isEqualTo(PollStep.continueAfter(Duration.ofSeconds(1)));
    }

    private void givenPollFails(RuntimeException failure) {
        when(botApi.getUpdates(TOKEN, 0)).thenThrow(failure);
    }
}
