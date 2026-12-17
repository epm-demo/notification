package com.platform.notification.service.exceptions;

import com.platform.notification.entities.recipient.Channel;
import java.util.UUID;

public class MissingContactException extends RuntimeException {

    public MissingContactException(UUID clientId, Channel channel) {
        super("Client %s prefers %s but has no %s contact".formatted(clientId, channel, channel));
    }
}
