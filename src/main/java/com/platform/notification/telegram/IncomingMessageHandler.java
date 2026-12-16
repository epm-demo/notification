package com.platform.notification.telegram;

public interface IncomingMessageHandler {

    void handle(ActiveBot bot, IncomingMessage message);
}
