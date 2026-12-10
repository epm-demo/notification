package com.platform.notification.event;

import static java.util.stream.Collectors.joining;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
public class EventPayloadReader {

    private final JsonMapper jsonMapper;
    private final Validator validator;

    public <T> T read(JsonNode payload, Class<T> type) {
        var value = toValue(payload, type);
        var violations = validator.validate(value);
        if (!violations.isEmpty()) {
            throw new UnprocessableEventException(
                    "Invalid %s payload: %s".formatted(type.getSimpleName(), describe(violations)));
        }
        return value;
    }

    private <T> T toValue(JsonNode payload, Class<T> type) {
        try {
            return jsonMapper.readerFor(type)
                    .without(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .readValue(payload);
        } catch (JacksonException e) {
            throw new UnprocessableEventException(
                    "%s payload does not match the contract".formatted(type.getSimpleName()), e);
        }
    }

    private static <T> String describe(Set<ConstraintViolation<T>> violations) {
        return violations.stream()
                .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
                .sorted()
                .collect(joining(", "));
    }
}
