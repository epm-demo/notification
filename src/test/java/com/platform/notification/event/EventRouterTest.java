package com.platform.notification.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.notification.service.payload.EventEnvelope;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class EventRouterTest {

    private static final String KNOWN_TYPE = "ClientChanged";

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Mock
    private EventHandler handler;

    private EventRouter router;

    @BeforeEach
    void setUp() {
        when(handler.eventType()).thenReturn(KNOWN_TYPE);
        router = new EventRouter(jsonMapper, List.of(handler));
    }

    @Test
    @SuppressWarnings("unchecked")
    void route_shouldCallHandler_whenEventTypeIsKnown() {
        var eventId = UUID.randomUUID();
        var body = envelope(eventId, KNOWN_TYPE, 1, "{\"name\":\"Acme\"}");

        router.route(body);

        ArgumentCaptor<EventEnvelope<JsonNode>> captor = ArgumentCaptor.forClass(EventEnvelope.class);
        verify(handler).handle(captor.capture());
        var handled = captor.getValue();
        assertThat(handled.eventId()).isEqualTo(eventId);
        assertThat(handled.eventType()).isEqualTo(KNOWN_TYPE);
        assertThat(handled.payload().path("name").asString()).isEqualTo("Acme");
    }

    @Test
    void route_shouldThrowUnprocessable_whenEventTypeIsUnknown() {
        var body = envelope(UUID.randomUUID(), "SomethingElse", 1, "{}");

        assertThatThrownBy(() -> router.route(body))
                .isInstanceOf(UnprocessableEventException.class)
                .hasMessageContaining("SomethingElse");
        verify(handler, never()).handle(any());
    }

    @Test
    void route_shouldThrowUnprocessable_whenBodyIsNotAnEnvelope() {
        assertThatThrownBy(() -> router.route("{\"eventId\": "))
                .isInstanceOf(UnprocessableEventException.class);
        verify(handler, never()).handle(any());
    }

    @Test
    void route_shouldAttachJacksonCause_whenBodyIsNotAnEnvelope() {
        assertThatThrownBy(() -> router.route("{\"eventId\": "))
                .isInstanceOf(UnprocessableEventException.class)
                .hasCauseInstanceOf(JacksonException.class);
    }

    @Test
    void route_shouldThrowUnprocessable_whenBodyIsJsonNull() {
        assertThatThrownBy(() -> router.route("null")).isInstanceOf(UnprocessableEventException.class);
    }

    @Test
    void route_shouldThrowUnprocessable_whenVersionIsUnsupported() {
        var body = envelope(UUID.randomUUID(), KNOWN_TYPE, 2, "{}");

        assertThatThrownBy(() -> router.route(body))
                .isInstanceOf(UnprocessableEventException.class)
                .hasMessageContaining("2");
        verify(handler, never()).handle(any());
    }

    @Test
    void route_shouldThrowUnprocessable_whenPayloadIsMissing() {
        var body = "{\"eventId\":\"%s\",\"eventType\":\"%s\",\"version\":1}".formatted(UUID.randomUUID(), KNOWN_TYPE);

        assertThatThrownBy(() -> router.route(body)).isInstanceOf(UnprocessableEventException.class);
        verify(handler, never()).handle(any());
    }

    @Test
    void route_shouldThrowUnprocessable_whenPayloadIsNull() {
        var body = envelope(UUID.randomUUID(), KNOWN_TYPE, 1, "null");

        assertThatThrownBy(() -> router.route(body)).isInstanceOf(UnprocessableEventException.class);
        verify(handler, never()).handle(any());
    }

    private static String envelope(UUID eventId, String eventType, int version, String payload) {
        return "{\"eventId\":\"%s\",\"eventType\":\"%s\",\"version\":%d,\"occurredAt\":\"2026-01-01T10:00:00Z\",\"payload\":%s}"
                .formatted(eventId, eventType, version, payload);
    }
}
