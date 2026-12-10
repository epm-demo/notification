package com.platform.notification.entities.recipient;

import java.util.UUID;

public record Recipient(UUID clientId, Channel channel, String address, String name) {

    @Override
    public String toString() {
        return "Recipient[clientId=%s, channel=%s]".formatted(clientId, channel);
    }
}
