package com.platform.notification.service.channel;

import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.recipient.Recipient;
import com.platform.notification.service.notification.NotificationMessage;
import com.platform.notification.service.payload.EventReference;

public interface NotificationChannel {

    Channel channel();

    void send(Recipient recipient, NotificationMessage message, EventReference event);
}
