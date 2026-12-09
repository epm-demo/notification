package com.platform.notification.service.channel;

import com.platform.notification.config.NotificationProperties;
import com.platform.notification.domain.recipient.Channel;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class ChannelRegistry {

    private final Map<Channel, NotificationChannel> channels = new EnumMap<>(Channel.class);

    public ChannelRegistry(List<NotificationChannel> notificationChannels, NotificationProperties properties) {
        notificationChannels.forEach(this::register);
        requireRoutedChannelsImplemented(properties);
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

    private void requireRoutedChannelsImplemented(NotificationProperties properties) {
        properties.routing()
                .values()
                .stream()
                .flatMap(Collection::stream)
                .filter(channel -> !channels.containsKey(channel))
                .findFirst()
                .ifPresent(channel -> {
                    throw new ChannelNotImplementedException(channel);
                });
    }
}
