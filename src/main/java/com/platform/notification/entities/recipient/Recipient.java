package com.platform.notification.entities.recipient;

import com.platform.notification.service.notification.NotificationKind;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public record Recipient(UUID clientId, String name, Map<Channel, ChannelContact> contacts,
        NotificationPreferences preferences) {

    public Recipient {
        contacts = Map.copyOf(contacts);
    }

    public Channel preferredChannel(NotificationKind kind) {
        return preferences.channelFor(kind);
    }

    public Optional<ChannelContact> contactFor(Channel channel) {
        return Optional.ofNullable(contacts.get(channel));
    }

    @Override
    public String toString() {
        return "Recipient[clientId=%s, channels=%s]".formatted(clientId, contacts.keySet());
    }
}
