package com.platform.notification.service.channel;

import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.service.exceptions.ChannelNotImplementedException;
import com.platform.notification.service.exceptions.DuplicateChannelException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class ChannelRegistry {

    private final Map<Channel, NotificationChannel> channels = new EnumMap<>(Channel.class);

    public ChannelRegistry(List<NotificationChannel> notificationChannels) {
        notificationChannels.forEach(this::register);
    }

    public NotificationChannel channelFor(Channel channel) {
        return Optional.ofNullable(channels.get(channel))
                .orElseThrow(() -> new ChannelNotImplementedException(channel));
    }

    private void register(NotificationChannel notificationChannel) {
        var channel = notificationChannel.channel();
        if (channels.putIfAbsent(channel, notificationChannel) != null) {
            throw new DuplicateChannelException(channel);
        }
    }
}
