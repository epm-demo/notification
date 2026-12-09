package com.platform.notification.service.channel;

import com.platform.notification.domain.recipient.Channel;
import com.platform.notification.domain.recipient.Recipient;
import com.platform.notification.service.notification.NotificationMessage;

public interface NotificationChannel {

    Channel channel();

    void send(Recipient recipient, NotificationMessage message);
}
