package com.platform.notification.support;

import com.platform.notification.event.EventPayloadReader;
import jakarta.validation.Validation;
import tools.jackson.databind.json.JsonMapper;

public final class PayloadReading {

    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    private PayloadReading() {}

    public static <T> T read(String payloadJson, Class<T> type) {
        try (var validatorFactory = Validation.buildDefaultValidatorFactory()) {
            var reader = new EventPayloadReader(JSON_MAPPER, validatorFactory.getValidator());
            return reader.read(JSON_MAPPER.readTree(payloadJson), type);
        }
    }
}
