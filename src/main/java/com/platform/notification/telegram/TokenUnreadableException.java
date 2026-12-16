package com.platform.notification.telegram;

public class TokenUnreadableException extends RuntimeException {

    public TokenUnreadableException(String secretId, Throwable cause) {
        super("Secret %s could not be read".formatted(secretId), cause);
    }
}
