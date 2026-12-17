package com.platform.notification.entities.recipient;

import com.platform.notification.service.notification.NotificationKind;
import java.util.Map;

public record NotificationPreferences(Map<NotificationKind, Channel> channels) {

    private static final Channel DEFAULT_CHANNEL = Channel.EMAIL;

    public NotificationPreferences {
        channels = Map.copyOf(channels);
    }

    public static NotificationPreferences none() {
        return new NotificationPreferences(Map.of());
    }

    public Channel channelFor(NotificationKind kind) {
        return channels.getOrDefault(kind, DEFAULT_CHANNEL);
    }
}
