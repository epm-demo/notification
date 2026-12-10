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

    private static final UUID CLIENT_ID = UUID.fromString("5d2b7e64-0c1f-4a8e-b3f9-7a6c2e9d1b40");
    private static final UUID PRICE_TYPE_ID = UUID.fromString("7f3e2d1c-0b9a-4c8d-9e6f-5a4b3c2d1e0f");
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
        var result = reader.read(client("Acme", EMAIL), ClientChangedPayload.class);

        assertThat(result).isEqualTo(new ClientChangedPayload(CLIENT_ID, "Acme", EMAIL, PRICE_TYPE_ID));
    }

    @Test
    void read_shouldIgnoreUnknownFields_whenPayloadHasExtraFields() {
        var node = json("""
                {"clientId":"%s","name":"Acme","email":"%s","priceTypeId":"%s","extra":"value"}"""
                .formatted(CLIENT_ID, EMAIL, PRICE_TYPE_ID));

        var result = reader.read(node, ClientChangedPayload.class);

        assertThat(result).isEqualTo(new ClientChangedPayload(CLIENT_ID, "Acme", EMAIL, PRICE_TYPE_ID));
    }

    @Test
    void read_shouldThrowUnprocessableWithJacksonCause_whenPayloadHasWrongShape() {
        var node = json("""
                {"clientId":"not-a-uuid","name":"Acme"}""");

        assertThatThrownBy(() -> reader.read(node, ClientChangedPayload.class))
                .isInstanceOf(UnprocessableEventException.class)
                .hasMessageContaining("ClientChangedPayload")
                .hasCauseInstanceOf(JacksonException.class);
    }

    @Test
    void read_shouldThrowUnprocessable_whenValidationFails() {
        var node = client(" ", EMAIL);

        assertThatThrownBy(() -> reader.read(node, ClientChangedPayload.class))
                .isInstanceOf(UnprocessableEventException.class)
                .hasMessageContaining("name");
    }

    @Test
    void read_shouldNotExposeEmail_whenEmailIsInvalid() {
        var invalidEmail = "broken.example.com";
        var node = client("Acme", invalidEmail);

        assertThatThrownBy(() -> reader.read(node, ClientChangedPayload.class))
                .isInstanceOf(UnprocessableEventException.class)
                .hasMessageContaining("email")
                .hasMessageNotContaining(invalidEmail);
    }

    @Test
    void read_shouldNameEveryMissingField_whenRequiredFieldsAreMissing() {
        var node = json("""
                {"name":"Acme","email":"%s"}""".formatted(EMAIL));

        assertThatThrownBy(() -> reader.read(node, ClientChangedPayload.class))
                .isInstanceOf(UnprocessableEventException.class)
                .hasMessageContaining("clientId")
                .hasMessageContaining("priceTypeId");
    }

    private JsonNode client(String name, String email) {
        return json("""
                {"clientId":"%s","name":"%s","email":"%s","priceTypeId":"%s"}"""
                .formatted(CLIENT_ID, name, email, PRICE_TYPE_ID));
    }

    private JsonNode json(String content) {
        return jsonMapper.readTree(content);
    }
}
