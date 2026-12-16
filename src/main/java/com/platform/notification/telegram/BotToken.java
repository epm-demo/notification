package com.platform.notification.telegram;

public final class BotToken {

    private final String value;

    public BotToken(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("A bot token must not be blank");
        }
        this.value = value;
    }

    String value() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof BotToken token && value.equals(token.value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }

    @Override
    public String toString() {
        return "BotToken[redacted]";
    }
}
