package com.platform.notification.telegram;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TokenRedactorTest {

    private static final String TOKEN = "123456789:AAH-fake_TokenValue";

    @Test
    void redact_shouldHideTokenInBotPath_whenUrlPresent() {
        var redacted = TokenRedactor.redact("POST https://api.telegram.org/bot" + TOKEN + "/getMe failed");

        assertThat(redacted).isEqualTo("POST https://api.telegram.org/bot<redacted>/getMe failed");
    }

    @Test
    void redact_shouldHideBareToken_whenNoPath() {
        assertThat(TokenRedactor.redact("token " + TOKEN + " rejected")).isEqualTo("token <redacted> rejected");
    }

    @Test
    void redact_shouldKeepText_whenNoToken() {
        assertThat(TokenRedactor.redact("Bad Request: chat not found")).isEqualTo("Bad Request: chat not found");
    }

    @Test
    void redact_shouldReturnEmpty_whenNull() {
        assertThat(TokenRedactor.redact(null)).isEmpty();
    }
}
