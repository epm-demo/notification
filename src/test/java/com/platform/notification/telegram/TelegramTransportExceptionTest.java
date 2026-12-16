package com.platform.notification.telegram;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.telegram.TelegramTransportException.FailureKind;
import org.junit.jupiter.api.Test;

class TelegramTransportExceptionTest {

    @Test
    void message_shouldRedactToken_whenDetailContainsUrl() {
        var failure = new TelegramTransportException("getMe", FailureKind.CONNECTION,
                "http://127.0.0.1/bot123456789:AAH-fake_Token/getMe");

        assertThat(failure.getMessage())
                .isEqualTo("Telegram getMe failed: CONNECTION http://127.0.0.1/bot<redacted>/getMe");
        assertThat(failure.getStackTrace()).isEmpty();
        assertThat(failure.method()).isEqualTo("getMe");
        assertThat(failure.failureKind()).isEqualTo(FailureKind.CONNECTION);
    }

    @Test
    void isInterrupted_shouldBeTrue_onlyWhenInterrupted() {
        assertThat(new TelegramTransportException("getUpdates", FailureKind.INTERRUPTED, "").isInterrupted()).isTrue();
        assertThat(new TelegramTransportException("getUpdates", FailureKind.TIMEOUT, "").isInterrupted()).isFalse();
    }
}
