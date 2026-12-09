package com.platform.notification.support;

import java.util.UUID;

public final class EventMessages {

    private EventMessages() {}

    public static String envelope(String eventType, String payloadJson) {
        return "{\"eventId\":\"%s\",\"eventType\":\"%s\",\"version\":1,\"occurredAt\":\"2026-01-01T10:00:00Z\",\"payload\":%s}"
                .formatted(UUID.randomUUID(), eventType, payloadJson);
    }

    public static String clientChanged(String clientId, String email) {
        return envelope("ClientChanged",
                "{\"clientId\":\"%s\",\"name\":\"Acme\",\"email\":\"%s\",\"priceTypeId\":\"%s\"}"
                        .formatted(clientId, email, UUID.randomUUID()));
    }

    public static String uniqueAddress(String clientId) {
        return "client-" + clientId + "@example.com";
    }
}
