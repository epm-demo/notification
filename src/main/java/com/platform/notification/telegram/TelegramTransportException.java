package com.platform.notification.telegram;

public class TelegramTransportException extends RuntimeException {

    public enum FailureKind {
        TIMEOUT,
        CONNECTION,
        INTERRUPTED
    }

    private final String method;
    private final FailureKind failureKind;

    public TelegramTransportException(String method, FailureKind failureKind, String detail) {
        super("Telegram %s failed: %s %s".formatted(method, failureKind, TokenRedactor.redact(detail)).strip(),
                null, false, false);
        this.method = method;
        this.failureKind = failureKind;
    }

    public String method() {
        return method;
    }

    public FailureKind failureKind() {
        return failureKind;
    }

    public boolean isInterrupted() {
        return failureKind == FailureKind.INTERRUPTED;
    }
}
