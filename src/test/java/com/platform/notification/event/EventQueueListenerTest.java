package com.platform.notification.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.doThrow;

import com.platform.notification.service.exceptions.RecipientNotFoundException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class EventQueueListenerTest {

    private static final String BODY = "{\"eventType\":\"ClientChanged\"}";
    private static final UUID CLIENT_ID = UUID.fromString("5d2b7e64-0c1f-4a8e-b3f9-7a6c2e9d1b40");

    @Mock
    private EventRouter router;

    @InjectMocks
    private EventQueueListener listener;

    @ParameterizedTest
    @MethodSource("routingFailures")
    void onMessage_shouldRethrowSoMessageStaysOnQueue_whenRoutingFails(RuntimeException failure) {
        doThrow(failure).when(router).route(BODY);

        assertThatThrownBy(() -> listener.onMessage(BODY)).isSameAs(failure);
    }

    @Test
    void onMessage_shouldLogJacksonCauseWithoutPayload_whenJsonIsMalformed(CapturedOutput output) {
        var malformedBody = "{\"email\":\"jane.doe@example.com\", \"items\": [1, 2";
        var jacksonCause = parseFailure(malformedBody);
        doThrow(new UnprocessableEventException("Message body is not a valid event envelope", jacksonCause))
                .when(router)
                .route(malformedBody);

        assertThatThrownBy(() -> listener.onMessage(malformedBody)).isInstanceOf(UnprocessableEventException.class);

        assertThat(output.getAll())
                .contains(jacksonCause.getClass().getName())
                .doesNotContain("jane.doe@example.com");
    }

    private static Stream<Named<RuntimeException>> routingFailures() {
        return Stream.of(
                Named.of("unprocessable", new UnprocessableEventException("Unknown event type Strange")),
                Named.of("recipient not found", new RecipientNotFoundException(CLIENT_ID)),
                Named.of("unexpected", new IllegalStateException("database down")),
                Named.of("telegram circuit open", CallNotPermittedException.createCallNotPermittedException(
                        CircuitBreaker.ofDefaults("telegram"))));
    }

    private static JacksonException parseFailure(String body) {
        return catchThrowableOfType(JacksonException.class, () -> JsonMapper.builder().build().readTree(body));
    }
}
