package com.platform.notification.service.notification;

import com.platform.notification.domain.recipient.Channel;
import java.util.UUID;

public class RecipientNotFoundException extends RuntimeException {

    private final UUID clientId;
    private final Channel channel;

    public RecipientNotFoundException(UUID clientId, Channel channel) {
        super("No %s recipient for client %s".formatted(channel, clientId));
        this.clientId = clientId;
        this.channel = channel;
    }

    public UUID clientId() {
        return clientId;
    }

    public Channel channel() {
        return channel;
    }
}
