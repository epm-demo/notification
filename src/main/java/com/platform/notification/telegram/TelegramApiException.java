package com.platform.notification.telegram;

import java.time.Duration;
import java.util.Locale;
import java.util.Optional;

public class TelegramApiException extends RuntimeException {

    private static final int BAD_REQUEST = 400;
    private static final int UNAUTHORIZED = 401;
    private static final int FORBIDDEN = 403;
    private static final int NOT_FOUND = 404;
    private static final int CONFLICT = 409;
    private static final int TOO_MANY_REQUESTS = 429;

    private final String method;
    private final int errorCode;
    private final String description;
    private final long retryAfterSeconds;

    public TelegramApiException(String method, int errorCode, String description, long retryAfterSeconds) {
        super("Telegram %s failed with %d: %s".formatted(method, errorCode, TokenRedactor.redact(description)),
                null, false, false);
        this.method = method;
        this.errorCode = errorCode;
        this.description = TokenRedactor.redact(description);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public String method() {
        return method;
    }

    public int errorCode() {
        return errorCode;
    }

    public Optional<Duration> retryAfter() {
        return retryAfterSeconds > 0 ? Optional.of(Duration.ofSeconds(retryAfterSeconds)) : Optional.empty();
    }

    public boolean isTokenRejected() {
        return errorCode == UNAUTHORIZED || errorCode == NOT_FOUND;
    }

    public boolean isWebhookConflict() {
        return errorCode == CONFLICT && mentions("webhook");
    }

    public boolean isPollConflict() {
        return errorCode == CONFLICT && !isWebhookConflict();
    }

    public boolean isRateLimited() {
        return errorCode == TOO_MANY_REQUESTS;
    }

    public boolean isChatUnreachable() {
        return errorCode == FORBIDDEN || (errorCode == BAD_REQUEST && mentions("chat not found"));
    }

    private boolean mentions(String phrase) {
        return description.toLowerCase(Locale.ROOT).contains(phrase);
    }
}
