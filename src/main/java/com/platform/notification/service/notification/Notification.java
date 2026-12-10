package com.platform.notification.service.notification;

import java.util.Objects;
import java.util.UUID;

public abstract class Notification {

    private final NotificationKind kind;
    private final UUID clientId;

    protected Notification(NotificationKind kind, UUID clientId) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.clientId = Objects.requireNonNull(clientId, "clientId");
    }

    public NotificationKind kind() {
        return kind;
    }

    public UUID clientId() {
        return clientId;
    }

    public abstract NotificationMessage compose(NotificationTexts texts);
}
