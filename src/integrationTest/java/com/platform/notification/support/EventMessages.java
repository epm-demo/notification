package com.platform.notification.support;

import java.util.UUID;

public final class EventMessages {

    private static final String PRICE_TYPE_ID = "7f3e2d1c-0b9a-4c8d-9e6f-5a4b3c2d1e0f";

    private EventMessages() {}

    public static String envelope(String eventType, String payloadJson) {
        return """
                {"eventId":"%s","eventType":"%s","version":1,"occurredAt":"2026-01-01T10:00:00Z","payload":%s}"""
                .formatted(UUID.randomUUID(), eventType, payloadJson);
    }

    public static String clientChanged(String clientId, String email) {
        return clientChanged(clientId, "Acme", email);
    }

    public static String clientChanged(String clientId, String name, String email) {
        return envelope("ClientChanged", """
                {"clientId":"%s","name":"%s","email":"%s","priceTypeId":"%s"}"""
                .formatted(clientId, name, email, PRICE_TYPE_ID));
    }

    public static String uniqueAddress(String clientId) {
        return "client-" + clientId + "@example.com";
    }
}
