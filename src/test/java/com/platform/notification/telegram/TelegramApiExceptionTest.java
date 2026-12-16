package com.platform.notification.telegram;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class TelegramApiExceptionTest {

    @Test
    void message_shouldRedactToken_whenDescriptionContainsIt() {
        var failure = new TelegramApiException("getMe", 401, "Unauthorized /bot123456789:AAH-fake_Token", 0);

        assertThat(failure.getMessage()).isEqualTo("Telegram getMe failed with 401: Unauthorized /bot<redacted>");
        assertThat(failure.getStackTrace()).isEmpty();
        assertThat(failure.getCause()).isNull();
    }

    @Test
    void isTokenRejected_shouldBeTrue_whenUnauthorizedOrNotFound() {
        assertThat(failure(401, "Unauthorized").isTokenRejected()).isTrue();
        assertThat(failure(404, "Not Found").isTokenRejected()).isTrue();
        assertThat(failure(400, "Bad Request").isTokenRejected()).isFalse();
    }

    @Test
    void isWebhookConflict_shouldBeTrue_whenConflictMentionsWebhook() {
        var failure = failure(409, "Conflict: can't use getUpdates method while webhook is active");

        assertThat(failure.isWebhookConflict()).isTrue();
        assertThat(failure.isPollConflict()).isFalse();
    }

    @Test
    void isPollConflict_shouldBeTrue_whenAnotherConsumerPolls() {
        var failure = failure(409, "Conflict: terminated by other getUpdates request");

        assertThat(failure.isPollConflict()).isTrue();
        assertThat(failure.isWebhookConflict()).isFalse();
    }

    @Test
    void conflictChecks_shouldBeFalse_whenNotConflict() {
        assertThat(failure(500, "webhook").isWebhookConflict()).isFalse();
        assertThat(failure(500, "Internal").isPollConflict()).isFalse();
    }

    @Test
    void isRateLimited_shouldExposeRetryAfter_whenTooManyRequests() {
        var failure = new TelegramApiException("sendMessage", 429, "Too Many Requests: retry after 3", 3);

        assertThat(failure.isRateLimited()).isTrue();
        assertThat(failure.retryAfter()).contains(Duration.ofSeconds(3));
        assertThat(failure.method()).isEqualTo("sendMessage");
        assertThat(failure.errorCode()).isEqualTo(429);
    }

    @Test
    void retryAfter_shouldBeEmpty_whenNotGiven() {
        assertThat(failure(429, "Too Many Requests").retryAfter()).isEmpty();
        assertThat(failure(500, "Internal").isRateLimited()).isFalse();
    }

    @Test
    void isChatUnreachable_shouldBeTrue_whenBlockedOrChatMissing() {
        assertThat(failure(403, "Forbidden: bot was blocked by the user").isChatUnreachable()).isTrue();
        assertThat(failure(400, "Bad Request: chat not found").isChatUnreachable()).isTrue();
        assertThat(failure(400, "Bad Request: message is too long").isChatUnreachable()).isFalse();
        assertThat(failure(500, "chat not found").isChatUnreachable()).isFalse();
    }

    private static TelegramApiException failure(int errorCode, String description) {
        return new TelegramApiException("sendMessage", errorCode, description, 0);
    }
}
