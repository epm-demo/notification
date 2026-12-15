package com.platform.notification.event;

import com.platform.notification.service.payload.EventEnvelope;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class EventRouter {

    private static final int SUPPORTED_VERSION = 1;
    private static final TypeReference<EventEnvelope<JsonNode>> ENVELOPE_TYPE = new TypeReference<>() {};

    private final JsonMapper jsonMapper;
    private final Map<String, EventHandler> handlers;

    public EventRouter(JsonMapper jsonMapper, List<EventHandler> eventHandlers) {
        this.jsonMapper = jsonMapper;
        this.handlers = eventHandlers.stream().collect(Collectors.toMap(EventHandler::eventType, Function.identity()));
    }

    public void route(String body) {
        var envelope = readEnvelope(body);
        requireSupported(envelope);
        var handler = handlers.get(envelope.eventType());
        if (handler == null) {
            throw new UnprocessableEventException("Unknown event type " + envelope.eventType());
        }
        handler.handle(envelope);
    }

    private EventEnvelope<JsonNode> readEnvelope(String body) {
        try {
            var envelope = jsonMapper.readValue(body, ENVELOPE_TYPE);
            if (envelope == null) {
                throw new UnprocessableEventException("Message body is not a valid event envelope");
            }
            return envelope;
        } catch (JacksonException e) {
            throw new UnprocessableEventException("Message body is not a valid event envelope", e);
        }
    }

    private static void requireSupported(EventEnvelope<JsonNode> envelope) {
        if (envelope.eventId() == null) {
            throw new UnprocessableEventException("Event %s has no eventId".formatted(envelope.eventType()));
        }
        if (envelope.version() != SUPPORTED_VERSION) {
            throw new UnprocessableEventException(
                    "Unsupported version %d of event %s".formatted(envelope.version(), envelope.eventType()));
        }
        var payload = envelope.payload();
        if (payload == null || payload.isNull() || payload.isMissingNode()) {
            throw new UnprocessableEventException("Event %s has no payload".formatted(envelope.eventType()));
        }
    }
}
