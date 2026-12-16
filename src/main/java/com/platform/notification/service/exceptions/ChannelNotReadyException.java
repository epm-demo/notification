package com.platform.notification.service.exceptions;

import com.platform.notification.entities.recipient.Channel;

public class ChannelNotReadyException extends CodedException {

    public ChannelNotReadyException(Channel channel) {
        super("error.conflict.channel-not-ready", channel.name());
    }
}
