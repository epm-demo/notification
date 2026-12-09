package com.platform.notification.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.notification.service.payload.ClientChangedPayload;
import com.platform.notification.service.payload.EventEnvelope;
import com.platform.notification.service.recipient.RecipientService;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class ClientChangedHandlerTest {

    @Mock
    private EventPayloadReader payloadReader;

    @Mock
    private RecipientService recipientService;

    @InjectMocks
    private ClientChangedHandler handler;

    @Test
    void handle_shouldSaveRecipient_whenPayloadIsValid() {
        var payloadNode = JsonMapper.builder().build().readTree("{\"name\":\"Acme\"}");
        var client = new ClientChangedPayload(UUID.randomUUID(), "Acme", "jane.doe@example.com", UUID.randomUUID());
        when(payloadReader.read(payloadNode, ClientChangedPayload.class)).thenReturn(client);
        var envelope = new EventEnvelope<JsonNode>(UUID.randomUUID(), "ClientChanged", 1, Instant.now(), payloadNode);

        handler.handle(envelope);

        verify(recipientService).save(client);
    }

    @Test
    void eventType_shouldBeClientChanged() {
        assertThat(handler.eventType()).isEqualTo("ClientChanged");
    }
}
