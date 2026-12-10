package com.platform.notification.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import com.platform.notification.event.clientchanged.ClientChangedHandler;
import com.platform.notification.service.exceptions.RecipientNotFoundException;
import com.platform.notification.service.recipient.RecipientService;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
    private static final String EMAIL = "jane.doe@example.com";

    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    private static ValidatorFactory validatorFactory;

    @Mock
    private EventRouter router;

    @Mock
    private RecipientService recipientService;

    @InjectMocks
    private EventQueueListener listener;

    @BeforeAll
    static void createValidatorFactory() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
    }

    @AfterAll
    static void closeValidatorFactory() {
        validatorFactory.close();
    }

    @Test
    void onMessage_shouldDelegateToRouter_whenMessageArrives() {
        listener.onMessage(BODY);

        verify(router).route(BODY);
    }

    @Test
    void onMessage_shouldLogAndRethrow_whenEventIsUnprocessable(CapturedOutput output) {
        var failure = new UnprocessableEventException("Unknown event type Strange");
        doThrow(failure).when(router).route(BODY);

        assertThatThrownBy(() -> listener.onMessage(BODY)).isSameAs(failure);

        assertThat(output.getAll()).contains("QUEUE_MESSAGE_UNPROCESSABLE").contains("Unknown event type Strange");
    }

    @Test
    void onMessage_shouldLogJacksonCauseWithoutPayload_whenJsonIsMalformed(CapturedOutput output) {
        var malformedBody = "{\"email\":\"" + EMAIL + "\", \"items\": [1, 2";
        var jacksonCause = parseFailure(malformedBody);
        doThrow(new UnprocessableEventException("Message body is not a valid event envelope", jacksonCause))
                .when(router)
                .route(malformedBody);

        assertThatThrownBy(() -> listener.onMessage(malformedBody)).isInstanceOf(UnprocessableEventException.class);

        assertThat(output.getAll()).contains(jacksonCause.getClass().getName()).doesNotContain(EMAIL);
    }

    @Test
    void onMessage_shouldLogAndRethrow_whenHandlingFails(CapturedOutput output) {
        var failure = new IllegalStateException("database down");
        doThrow(failure).when(router).route(BODY);

        assertThatThrownBy(() -> listener.onMessage(BODY)).isSameAs(failure);

        assertThat(output.getAll()).contains("QUEUE_MESSAGE_FAILED").contains("database down");
    }

    @Test
    void onMessage_shouldLogAndRethrow_whenRecipientIsMissing(CapturedOutput output) {
        var clientId = UUID.randomUUID();
        var failure = new RecipientNotFoundException(clientId);
        doThrow(failure).when(router).route(BODY);

        assertThatThrownBy(() -> listener.onMessage(BODY)).isSameAs(failure);

        assertThat(output.getAll())
                .contains("RECIPIENT_NOT_FOUND")
                .contains(clientId.toString())
                .doesNotContain("QUEUE_MESSAGE_FAILED");
    }

    @Test
    void onMessage_shouldNotLogEmail_whenPayloadFailsValidation(CapturedOutput output) {
        var realListener = realListener();
        var body = clientChanged("not-an-email-" + EMAIL.replace("@", " at "));

        assertThatThrownBy(() -> realListener.onMessage(body)).isInstanceOf(UnprocessableEventException.class);

        assertThat(output.getAll()).doesNotContain(EMAIL).doesNotContain("not-an-email-");
    }

    @Test
    void onMessage_shouldNotLogEmail_whenRecipientIsSaved(CapturedOutput output) {
        var realListener = realListener();

        realListener.onMessage(clientChanged(EMAIL));

        verify(recipientService).save(any());
        assertThat(output.getAll()).contains("RECIPIENT_SAVED").doesNotContain(EMAIL);
    }

    @Test
    void onMessage_shouldNotLogEmail_whenSavingFails(CapturedOutput output) {
        var realListener = realListener();
        doThrow(new IllegalStateException("table unavailable"))
                .when(recipientService)
                .save(any());

        assertThatThrownBy(() -> realListener.onMessage(clientChanged(EMAIL)))
                .isInstanceOf(IllegalStateException.class);

        assertThat(output.getAll()).doesNotContain(EMAIL);
    }

    private EventQueueListener realListener() {
        var payloadReader = new EventPayloadReader(JSON_MAPPER, validatorFactory.getValidator());
        var handler = new ClientChangedHandler(payloadReader, recipientService);
        return new EventQueueListener(new EventRouter(JSON_MAPPER, List.of(handler)));
    }

    private static JacksonException parseFailure(String body) {
        return catchThrowableOfType(JacksonException.class, () -> JSON_MAPPER.readTree(body));
    }

    private static String clientChanged(String email) {
        return ("{\"eventId\":\"%s\",\"eventType\":\"ClientChanged\",\"version\":1,"
                + "\"occurredAt\":\"2026-01-01T10:00:00Z\",\"payload\":{\"clientId\":\"%s\",\"name\":\"Acme\","
                + "\"email\":\"%s\",\"priceTypeId\":\"%s\"}}")
                .formatted(UUID.randomUUID(), UUID.randomUUID(), email, UUID.randomUUID());
    }
}
