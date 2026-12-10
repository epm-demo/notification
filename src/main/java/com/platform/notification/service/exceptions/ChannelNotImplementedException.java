package com.platform.notification.service.exceptions;

import com.platform.notification.entities.recipient.Channel;

public class ChannelNotImplementedException extends RuntimeException {

    public ChannelNotImplementedException(Channel channel) {
        super("Channel %s has no implementation".formatted(channel));
    }
}
