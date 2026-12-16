package com.platform.notification.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.notification.support.MutableClock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TelegramUpdatePollerTest {

    private static final ActiveBot BOT = new ActiveBot(new BotToken("123456789:AAH-fake_Token"), "epm_bot");

    @Mock
    private TelegramBotApi botApi;

    @Mock
    private IncomingMessageHandler messageHandler;

    @Mock
    private TelegramBot telegramBot;

    private TelegramUpdatePoller poller;

    @BeforeEach
    void setUp() {
        poller = new TelegramUpdatePoller(botApi, messageHandler, telegramBot, new MutableClock(Instant.EPOCH));
    }

    @AfterEach
    void tearDown() {
        poller.stop();
    }

    @Test
    void start_shouldPollOnNamedThread_whenStarted() {
        when(botApi.getUpdates(any(), anyLong())).thenAnswer(invocation -> {
            assertThat(Thread.currentThread().getName()).isEqualTo("telegram-poller");
            Thread.sleep(10);
            return new UpdateBatch(0, List.of());
        });

        poller.start(BOT);

        assertThat(poller.isPolling()).isTrue();
        verify(botApi, timeout(2_000).atLeast(2)).getUpdates(any(), anyLong());
    }

    @Test
    void stop_shouldEndPolling_whenPolling() {
        when(botApi.getUpdates(any(), anyLong())).thenReturn(new UpdateBatch(0, List.of()));
        poller.start(BOT);

        poller.stop();

        assertThat(poller.isPolling()).isFalse();
    }

    @Test
    void stop_shouldDoNothing_whenNeverStarted() {
        poller.stop();

        assertThat(poller.isPolling()).isFalse();
    }

    @Test
    void poller_shouldFinish_whenSessionStops() {
        when(botApi.getUpdates(any(), anyLong()))
                .thenThrow(new TelegramApiException("getUpdates", 401, "Unauthorized", 0));

        poller.start(BOT);

        await().atMost(Duration.ofSeconds(2)).until(() -> !poller.isPolling());
        verify(telegramBot, atLeastOnce()).deactivateIfCurrent(BOT);
    }

    @Test
    void stop_shouldInterruptPause_whenBackingOff() {
        when(botApi.getUpdates(any(), anyLong()))
                .thenThrow(new TelegramApiException("getUpdates", 500, "Internal", 0));
        poller.start(BOT);
        verify(botApi, timeout(2_000)).getUpdates(any(), anyLong());

        poller.stop();

        assertThat(poller.isPolling()).isFalse();
    }
}
