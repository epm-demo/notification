package com.platform.notification.service.channel;

import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.recipient.ChannelContact;
import com.platform.notification.service.notification.NotificationMessage;
import com.platform.notification.service.payload.EventReference;
import java.util.UUID;

public interface NotificationChannel {

    Channel channel();

    void send(UUID clientId, ChannelContact contact, NotificationMessage message, EventReference event);
}
