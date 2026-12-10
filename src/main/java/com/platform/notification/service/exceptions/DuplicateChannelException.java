package com.platform.notification.service.exceptions;

import com.platform.notification.entities.recipient.Channel;

public class DuplicateChannelException extends RuntimeException {

    public DuplicateChannelException(Channel channel) {
        super("Channel %s has more than one implementation".formatted(channel));
    }
}
