package com.platform.notification.support;

import com.platform.notification.event.EventPayloadReader;
import com.platform.notification.service.payload.EventEnvelope;
import jakarta.validation.Validation;
import java.time.Instant;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

public final class PayloadReading {

    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();
    private static final UUID EVENT_ID = UUID.fromString("9b1d4f6a-2c3e-4a5b-8d7f-0e1a2b3c4d5e");
    private static final Instant OCCURRED_AT = Instant.parse("2026-01-01T10:00:00Z");
    private static final EventPayloadReader READER = new EventPayloadReader(
            JSON_MAPPER, Validation.buildDefaultValidatorFactory().getValidator());

    private PayloadReading() {}

    public static EventPayloadReader reader() {
        return READER;
    }

    public static <T> T read(String payloadJson, Class<T> type) {
        return reader().read(JSON_MAPPER.readTree(payloadJson), type);
    }

    public static EventEnvelope<JsonNode> envelope(String eventType, String payloadJson) {
        return new EventEnvelope<>(EVENT_ID, eventType, 1, OCCURRED_AT, JSON_MAPPER.readTree(payloadJson));
    }
}
