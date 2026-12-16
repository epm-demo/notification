package com.platform.notification.entities.telegram;

import java.time.Instant;
import java.util.UUID;

public record TelegramLink(UUID clientId, long chatId, String chatName, LinkStatus status, Instant linkedAt) {

    public boolean isLinked() {
        return status == LinkStatus.LINKED;
    }

    public TelegramLink blocked() {
        return new TelegramLink(clientId, chatId, chatName, LinkStatus.BLOCKED, linkedAt);
    }

    @Override
    public String toString() {
        return "TelegramLink[clientId=%s, status=%s]".formatted(clientId, status);
    }
}
