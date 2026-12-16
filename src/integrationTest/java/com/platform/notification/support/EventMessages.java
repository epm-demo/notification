package com.platform.notification.support;

import java.util.UUID;

public final class EventMessages {

    private static final String PRICE_TYPE_ID = "7f3e2d1c-0b9a-4c8d-9e6f-5a4b3c2d1e0f";

    private EventMessages() {}

    public static String envelope(String eventType, String payloadJson) {
        return envelope(UUID.randomUUID(), eventType, payloadJson);
    }

    public static String envelope(UUID eventId, String eventType, String payloadJson) {
        return """
                {"eventId":"%s","eventType":"%s","version":1,"occurredAt":"2026-01-01T10:00:00Z","payload":%s}"""
                .formatted(eventId, eventType, payloadJson);
    }

    public static String orderAcceptedPayload(String sourceOrderId, String clientId) {
        return """
                {"orderId":"e4f7c2a9-1b3d-4e6f-8a0c-5d9b2f7e1c34","sourceOrderId":"%s","clientId":"%s","lines":[\
                {"productId":"3c8a1f52-7d4e-4b19-a6c2-8e0f5d3b7a91","unitName":"box","coefficient":"12",\
                "quantity":"2","unitPrice":"10200.00"}]}""".formatted(sourceOrderId, clientId);
    }

    public static String orderRejectedPayload(String orderIdJson, String clientId) {
        return """
                {"orderId":%s,"sourceOrderId":"%s","clientId":"%s","reason":"Out of season"}"""
                .formatted(orderIdJson, UUID.randomUUID(), clientId);
    }

    public static String reportReadyPayload(String clientId) {
        return """
                {"reportId":"%s","clientId":"%s","downloadUrl":"https://reports.example.com/%s.pdf",\
                "expiresAt":"2026-12-08T09:15:30Z"}""".formatted(UUID.randomUUID(), clientId, UUID.randomUUID());
    }

    public static String clientChanged(String clientId, String email) {
        return clientChanged(clientId, "Acme", email);
    }

    public static String clientChanged(String clientId, String name, String email) {
        return envelope("ClientChanged", """
                {"clientId":"%s","name":"%s","email":"%s","priceTypeId":"%s"}"""
                .formatted(clientId, name, email, PRICE_TYPE_ID));
    }

    public static String clientLoginLinked(String clientId, String subjectId) {
        return envelope("ClientLoginLinked", """
                {"clientId":"%s","subjectId":"%s"}""".formatted(clientId, subjectId));
    }

    public static String uniqueAddress(String clientId) {
        return "client-" + clientId + "@example.com";
    }
}
