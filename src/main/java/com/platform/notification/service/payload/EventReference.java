package com.platform.notification.service.payload;

import java.util.UUID;

public record EventReference(UUID eventId, String eventType) {

    public EventReference {
        if (eventId == null) {
            throw new IllegalArgumentException("eventId is required");
        }
    }

    public static EventReference of(EventEnvelope<?> envelope) {
        return new EventReference(envelope.eventId(), envelope.eventType());
    }
}
