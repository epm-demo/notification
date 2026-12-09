package com.platform.notification.service.channel;

import com.platform.notification.domain.recipient.Channel;

public class ChannelNotImplementedException extends RuntimeException {

    public ChannelNotImplementedException(Channel channel) {
        super("Channel %s is routed but has no implementation".formatted(channel));
    }
}
