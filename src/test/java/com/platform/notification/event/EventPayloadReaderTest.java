package com.platform.notification.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.platform.notification.service.payload.ClientChangedPayload;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class EventPayloadReaderTest {

    private static final String EMAIL = "jane.doe@example.com";

    private static ValidatorFactory validatorFactory;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    private EventPayloadReader reader;

    @BeforeAll
    static void createValidatorFactory() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
    }

    @AfterAll
    static void closeValidatorFactory() {
        validatorFactory.close();
    }

    @BeforeEach
    void setUp() {
        reader = new EventPayloadReader(jsonMapper, validatorFactory.getValidator());
    }

    @Test
    void read_shouldReturnPayload_whenPayloadMatchesContract() {
        var clientId = UUID.randomUUID();
        var priceTypeId = UUID.randomUUID();

        var result = reader.read(payload(clientId, "Acme", EMAIL, priceTypeId, ""), ClientChangedPayload.class);

        assertThat(result).isEqualTo(new ClientChangedPayload(clientId, "Acme", EMAIL, priceTypeId));
    }

    @Test
    void read_shouldIgnoreUnknownFields_whenPayloadHasExtraFields() {
        var clientId = UUID.randomUUID();
        var priceTypeId = UUID.randomUUID();

        var result = reader.read(
                payload(clientId, "Acme", EMAIL, priceTypeId, ",\"extra\":\"value\""), ClientChangedPayload.class);

        assertThat(result.clientId()).isEqualTo(clientId);
        assertThat(result.email()).isEqualTo(EMAIL);
    }

    @Test
    void read_shouldThrowUnprocessable_whenPayloadHasWrongShape() {
        var node = jsonMapper.readTree("{\"clientId\":\"not-a-uuid\",\"name\":\"Acme\"}");

        assertThatThrownBy(() -> reader.read(node, ClientChangedPayload.class))
                .isInstanceOf(UnprocessableEventException.class)
                .hasMessageContaining("ClientChangedPayload");
    }

    @Test
    void read_shouldAttachJacksonCause_whenPayloadHasWrongShape() {
        var node = jsonMapper.readTree("{\"clientId\":\"not-a-uuid\",\"name\":\"Acme\"}");

        assertThatThrownBy(() -> reader.read(node, ClientChangedPayload.class))
                .isInstanceOf(UnprocessableEventException.class)
                .hasCauseInstanceOf(JacksonException.class);
    }

    @Test
    void read_shouldThrowUnprocessable_whenValidationFails() {
        var node = payload(UUID.randomUUID(), " ", EMAIL, UUID.randomUUID(), "");

        assertThatThrownBy(() -> reader.read(node, ClientChangedPayload.class))
                .isInstanceOf(UnprocessableEventException.class)
                .hasMessageContaining("name");
    }

    @Test
    void read_shouldNotExposeEmail_whenEmailIsInvalid() {
        var invalidEmail = "broken.example.com";
        var node = payload(UUID.randomUUID(), "Acme", invalidEmail, UUID.randomUUID(), "");

        assertThatThrownBy(() -> reader.read(node, ClientChangedPayload.class))
                .isInstanceOf(UnprocessableEventException.class)
                .hasMessageContaining("email")
                .hasMessageNotContaining(invalidEmail);
    }

    @Test
    void read_shouldThrowUnprocessable_whenRequiredFieldIsMissing() {
        var node = jsonMapper.readTree("{\"name\":\"Acme\",\"email\":\"" + EMAIL + "\"}");

        assertThatThrownBy(() -> reader.read(node, ClientChangedPayload.class))
                .isInstanceOf(UnprocessableEventException.class)
                .hasMessageContaining("clientId")
                .hasMessageContaining("priceTypeId")
                .hasMessageNotContaining(EMAIL);
    }

    private JsonNode payload(UUID clientId, String name, String email, UUID priceTypeId, String extra) {
        return jsonMapper.readTree("{\"clientId\":\"%s\",\"name\":\"%s\",\"email\":\"%s\",\"priceTypeId\":\"%s\"%s}"
                .formatted(clientId, name, email, priceTypeId, extra));
    }
}
