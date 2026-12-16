package com.platform.notification.telegram;

public record IncomingMessage(long chatId, String chatName, String text) {

    @Override
    public String toString() {
        return "IncomingMessage[redacted]";
    }
}
