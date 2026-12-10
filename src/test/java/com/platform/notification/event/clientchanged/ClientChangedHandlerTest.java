package com.platform.notification.event.clientchanged;

import static org.mockito.Mockito.verify;

import com.platform.notification.service.payload.ClientChangedPayload;
import com.platform.notification.service.recipient.RecipientService;
import com.platform.notification.support.PayloadReading;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ClientChangedHandlerTest {

    private static final UUID CLIENT_ID = UUID.fromString("5d2b7e64-0c1f-4a8e-b3f9-7a6c2e9d1b40");
    private static final UUID PRICE_TYPE_ID = UUID.fromString("7f3e2d1c-0b9a-4c8d-9e6f-5a4b3c2d1e0f");

    @Mock
    private RecipientService recipientService;

    private ClientChangedHandler handler;

    @BeforeEach
    void setUp() {
        handler = new ClientChangedHandler(PayloadReading.reader(), recipientService);
    }

    @Test
    void handle_shouldSaveRecipient_whenPayloadIsValid() {
        var payload = """
                {"clientId":"%s","name":"Acme","email":"jane.doe@example.com","priceTypeId":"%s"}"""
                .formatted(CLIENT_ID, PRICE_TYPE_ID);

        handler.handle(PayloadReading.envelope("ClientChanged", payload));

        verify(recipientService)
                .save(new ClientChangedPayload(CLIENT_ID, "Acme", "jane.doe@example.com", PRICE_TYPE_ID));
    }
}
