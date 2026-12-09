package com.platform.notification.service.channel;

import com.platform.notification.domain.recipient.Channel;

public class DuplicateChannelException extends RuntimeException {

    public DuplicateChannelException(Channel channel) {
        super("Channel %s has more than one implementation".formatted(channel));
    }
}
