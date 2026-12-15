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
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class EventRouterTest {

    private static final String KNOWN_TYPE = "ClientChanged";
    private static final UUID EVENT_ID = UUID.fromString("9b1d4f6a-2c3e-4a5b-8d7f-0e1a2b3c4d5e");
    private static final String MALFORMED_JSON = "{\"eventId\": ";
    private static final String WITHOUT_EVENT_ID = """
            {"eventType":"%s","version":1,"occurredAt":"2026-01-01T10:00:00Z","payload":{}}""".formatted(KNOWN_TYPE);

    @Mock
    private EventHandler handler;

    private EventRouter router;

    @BeforeEach
    void setUp() {
        when(handler.eventType()).thenReturn(KNOWN_TYPE);
        router = new EventRouter(JsonMapper.builder().build(), List.of(handler));
    }

    @Test
    @SuppressWarnings("unchecked")
    void route_shouldCallHandler_whenEventTypeIsKnown() {
        router.route(envelope(KNOWN_TYPE, 1, """
                {"name":"Acme"}"""));

        ArgumentCaptor<EventEnvelope<JsonNode>> captor = ArgumentCaptor.forClass(EventEnvelope.class);
        verify(handler).handle(captor.capture());
        var handled = captor.getValue();
        assertThat(handled.eventId()).isEqualTo(EVENT_ID);
        assertThat(handled.eventType()).isEqualTo(KNOWN_TYPE);
        assertThat(handled.payload().path("name").asString()).isEqualTo("Acme");
    }

    @ParameterizedTest
    @MethodSource("unprocessableBodies")
    void route_shouldThrowUnprocessableWithoutHandling_whenMessageInvalid(String body) {
        assertThatThrownBy(() -> router.route(body)).isInstanceOf(UnprocessableEventException.class);

        verify(handler, never()).handle(any());
    }

    @Test
    void route_shouldAttachJacksonCause_whenBodyIsNotJson() {
        assertThatThrownBy(() -> router.route(MALFORMED_JSON))
                .isInstanceOf(UnprocessableEventException.class)
                .hasCauseInstanceOf(JacksonException.class);
    }

    @Test
    void route_shouldExplainMissingEventId_whenEnvelopeHasNoEventId() {
        assertThatThrownBy(() -> router.route(WITHOUT_EVENT_ID))
                .isInstanceOf(UnprocessableEventException.class)
                .hasMessage("Event ClientChanged has no eventId");
    }

    private static Stream<Named<String>> unprocessableBodies() {
        return Stream.of(
                Named.of("not JSON", MALFORMED_JSON),
                Named.of("JSON null", "null"),
                Named.of("unknown event type", envelope("SomethingElse", 1, "{}")),
                Named.of("unsupported version", envelope(KNOWN_TYPE, 2, "{}")),
                Named.of("payload missing", """
                        {"eventId":"%s","eventType":"%s","version":1}""".formatted(EVENT_ID, KNOWN_TYPE)),
                Named.of("null payload", envelope(KNOWN_TYPE, 1, "null")),
                Named.of("eventId missing", WITHOUT_EVENT_ID),
                Named.of("eventId null", """
                        {"eventId":null,"eventType":"%s","version":1,"payload":{}}""".formatted(KNOWN_TYPE)));
    }

    private static String envelope(String eventType, int version, String payload) {
        return """
                {"eventId":"%s","eventType":"%s","version":%d,"occurredAt":"2026-01-01T10:00:00Z","payload":%s}"""
                .formatted(EVENT_ID, eventType, version, payload);
    }
}
