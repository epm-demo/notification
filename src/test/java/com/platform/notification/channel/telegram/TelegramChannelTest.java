package com.platform.notification.channel.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.platform.notification.config.telegram.TelegramResilienceConfig;
import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.recipient.TelegramContact;
import com.platform.notification.entities.telegram.LinkStatus;
import com.platform.notification.service.notification.NotificationMessage;
import com.platform.notification.service.payload.EventReference;
import com.platform.notification.service.telegram.TelegramLinkService;
import com.platform.notification.support.TelegramFixtures;
import com.platform.notification.telegram.ActiveBot;
import com.platform.notification.telegram.BotToken;
import com.platform.notification.telegram.TelegramApiException;
import com.platform.notification.telegram.TelegramBot;
import com.platform.notification.telegram.TelegramBotApi;
import com.platform.notification.telegram.TelegramTransportException;
import com.platform.notification.telegram.TelegramTransportException.FailureKind;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TelegramChannelTest {

    private static final BotToken TOKEN = new BotToken("123456789:AAH-fake_Token");
    private static final UUID CLIENT_ID = UUID.fromString("00000000-0000-0000-0000-000000000042");
    private static final long CHAT_ID = 555;
    private static final TelegramContact CONTACT = new TelegramContact(CHAT_ID, "Jane", LinkStatus.LINKED,
            Instant.EPOCH);
    private static final NotificationMessage MESSAGE = new NotificationMessage("Order accepted",
            "Order 7 is accepted.");
    private static final EventReference EVENT = new EventReference(UUID.randomUUID(), "OrderAccepted");
    private static final String TEXT = "Order accepted\n\nOrder 7 is accepted.";
    private static final int PAST_THE_WINDOW = TelegramFixtures.SLIDING_WINDOW * 2;

    @Mock
    private TelegramBotApi botApi;

    @Mock
    private TelegramLinkService linkService;

    @Mock
    private TelegramBot telegramBot;

    private TelegramChannel channel;

    @BeforeEach
    void setUp() {
        var circuitBreaker = new TelegramResilienceConfig().telegramCircuitBreaker(TelegramFixtures.properties());
        channel = new TelegramChannel(telegramBot, botApi, linkService, circuitBreaker);
    }

    @Test
    void channel_shouldBeTelegram() {
        assertThat(channel.channel()).isEqualTo(Channel.TELEGRAM);
    }

    @Test
    void send_shouldFail_whenBotInactive() {
        assertThatThrownBy(() -> channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT))
                .isInstanceOf(TelegramDeliveryException.class)
                .hasMessage("Telegram is not active");
        verifyNoInteractions(botApi);
    }

    @Test
    void send_shouldFail_whenTextTooLong() {
        activate();
        var longMessage = new NotificationMessage("Report", "x".repeat(TelegramChannel.MAX_TEXT_LENGTH));

        assertThatThrownBy(() -> channel.send(CLIENT_ID, CONTACT, longMessage, EVENT))
                .isInstanceOf(TelegramDeliveryException.class);
        verifyNoInteractions(botApi);
    }

    @Test
    void send_shouldSendSubjectAndBody_whenBotActive() {
        activate();

        channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT);

        verify(botApi).sendMessage(TOKEN, CHAT_ID, TEXT);
    }

    @Test
    void send_shouldRetryOnce_whenBrieflyRateLimited() {
        activate();
        doThrow(rateLimitedFor(1)).doNothing().when(botApi).sendMessage(TOKEN, CHAT_ID, TEXT);

        channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT);

        verify(botApi, times(2)).sendMessage(TOKEN, CHAT_ID, TEXT);
    }

    @Test
    void send_shouldFailWithoutRetry_whenRateLimitTooLong() {
        activate();
        doThrow(rateLimitedFor(30)).when(botApi).sendMessage(TOKEN, CHAT_ID, TEXT);

        assertThatThrownBy(() -> channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT))
                .isInstanceOf(TelegramDeliveryException.class);
        verify(botApi, times(1)).sendMessage(TOKEN, CHAT_ID, TEXT);
        verify(linkService, never()).markBlocked(CLIENT_ID, CHAT_ID);
    }

    @Test
    void send_shouldFailWithoutRetry_whenErrorHasRetryAfterButIsNotRateLimit() {
        activate();
        doThrow(new TelegramApiException("sendMessage", 500, "Internal", 1)).when(botApi)
                .sendMessage(TOKEN, CHAT_ID, TEXT);

        assertThatThrownBy(() -> channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT))
                .isInstanceOf(TelegramDeliveryException.class);
        verify(botApi, times(1)).sendMessage(TOKEN, CHAT_ID, TEXT);
    }

    @Test
    void send_shouldMarkLinkBlocked_whenUserBlockedTheBot() {
        activate();
        doThrow(new TelegramApiException("sendMessage", 403, "Forbidden: bot was blocked by the user", 0))
                .when(botApi)
                .sendMessage(TOKEN, CHAT_ID, TEXT);

        assertThatThrownBy(() -> channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT))
                .isInstanceOf(TelegramDeliveryException.class);
        verify(linkService).markBlocked(CLIENT_ID, CHAT_ID);
    }

    @Test
    void send_shouldFail_whenConnectionFails() {
        activate();
        doThrow(new TelegramTransportException("sendMessage", FailureKind.CONNECTION, "ConnectException"))
                .when(botApi)
                .sendMessage(TOKEN, CHAT_ID, TEXT);

        assertThatThrownBy(() -> channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT))
                .isInstanceOf(TelegramDeliveryException.class)
                .hasCauseInstanceOf(TelegramTransportException.class);
    }

    @Test
    void send_shouldFailAndKeepInterruptFlag_whenInterruptedWhileWaiting() {
        activate();
        doThrow(rateLimitedFor(1)).when(botApi).sendMessage(TOKEN, CHAT_ID, TEXT);
        Thread.currentThread().interrupt();

        try {
            assertThatThrownBy(() -> channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT))
                    .isInstanceOf(TelegramDeliveryException.class)
                    .hasMessageContaining("Interrupted");
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }

    @ParameterizedTest
    @MethodSource("transientFailures")
    void send_shouldFailWithoutCallingTelegram_whenTransientFailuresOpenTheCircuit(RuntimeException failure) {
        activate();
        doThrow(failure).when(botApi).sendMessage(TOKEN, CHAT_ID, TEXT);
        sendRepeatedly(TelegramFixtures.MINIMUM_CALLS);

        assertThatThrownBy(() -> channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT))
                .isInstanceOf(CallNotPermittedException.class);

        verify(botApi, times(TelegramFixtures.MINIMUM_CALLS)).sendMessage(TOKEN, CHAT_ID, TEXT);
    }

    @ParameterizedTest
    @MethodSource("permanentFailures")
    void send_shouldStillCallTelegram_whenPermanentFailuresRepeatPastTheWindow(RuntimeException failure) {
        activate();
        doThrow(failure).when(botApi).sendMessage(TOKEN, CHAT_ID, TEXT);
        sendRepeatedly(PAST_THE_WINDOW);

        assertThatThrownBy(() -> channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT))
                .isInstanceOf(TelegramDeliveryException.class)
                .hasCause(failure);

        verify(botApi, times(PAST_THE_WINDOW + 1)).sendMessage(TOKEN, CHAT_ID, TEXT);
    }

    @Test
    void send_shouldStillCallTelegram_whenInterruptedRateLimitWaitsRepeatPastTheWindow() {
        activate();
        doThrow(rateLimitedFor(1)).when(botApi).sendMessage(TOKEN, CHAT_ID, TEXT);
        Thread.currentThread().interrupt();

        try {
            sendRepeatedly(PAST_THE_WINDOW);

            assertThatThrownBy(() -> channel.send(CLIENT_ID, CONTACT, MESSAGE, EVENT))
                    .isInstanceOf(TelegramDeliveryException.class)
                    .hasMessageContaining("Interrupted");
            verify(botApi, times(PAST_THE_WINDOW + 1)).sendMessage(TOKEN, CHAT_ID, TEXT);
        } finally {
            Thread.interrupted();
        }
    }

    private void sendRepeatedly(int times) {
        IntStream.range(0, times)
                .forEach(attempt -> catchThrowable(() -> channel.send(CLIENT_ID, CONTACT,
                        MESSAGE, EVENT)));
    }

    private static Stream<Named<RuntimeException>> transientFailures() {
        return Stream.of(
                Named.of("rate limited too long to wait", rateLimitedFor(30)),
                Named.of("internal server error", apiError(500, "Internal Server Error")),
                Named.of("bad gateway", apiError(502, "Bad Gateway")),
                Named.of("service unavailable", apiError(503, "Service Unavailable")),
                Named.of("timeout", transportFailure(FailureKind.TIMEOUT)),
                Named.of("connection failure", transportFailure(FailureKind.CONNECTION)));
    }

    private static Stream<Named<RuntimeException>> permanentFailures() {
        return Stream.of(
                Named.of("blocked by the user", apiError(403, "Forbidden: bot was blocked by the user")),
                Named.of("chat not found", apiError(400, "Bad Request: chat not found")),
                Named.of("token unauthorized", apiError(401, "Unauthorized")),
                Named.of("token not found", apiError(404, "Not Found")),
                Named.of("interrupted request", transportFailure(FailureKind.INTERRUPTED)));
    }

    private static TelegramApiException apiError(int errorCode, String description) {
        return new TelegramApiException("sendMessage", errorCode, description, 0);
    }

    private static TelegramTransportException transportFailure(FailureKind kind) {
        return new TelegramTransportException("sendMessage", kind, kind.name());
    }

    private void activate() {
        when(telegramBot.active()).thenReturn(Optional.of(new ActiveBot(TOKEN, "epm_bot")));
    }

    private static TelegramApiException rateLimitedFor(long seconds) {
        return new TelegramApiException("sendMessage", 429, "Too Many Requests", seconds);
    }
}
