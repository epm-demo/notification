package com.platform.notification.service.recipient;

import static org.mockito.Mockito.verify;

import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.recipient.Recipient;
import com.platform.notification.repositories.RecipientRepository;
import com.platform.notification.service.payload.ClientChangedPayload;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RecipientServiceTest {

    private static final UUID CLIENT_ID = UUID.fromString("5d2b7e64-0c1f-4a8e-b3f9-7a6c2e9d1b40");
    private static final UUID PRICE_TYPE_ID = UUID.fromString("7f3e2d1c-0b9a-4c8d-9e6f-5a4b3c2d1e0f");

    @Mock
    private RecipientRepository recipientRepository;

    @InjectMocks
    private RecipientService recipientService;

    @Test
    void save_shouldStoreEmailRecipient_whenClientChanges() {
        var client = new ClientChangedPayload(CLIENT_ID, "Acme", "jane.doe@example.com", PRICE_TYPE_ID);

        recipientService.save(client);

        verify(recipientRepository)
                .save(new Recipient(CLIENT_ID, Channel.EMAIL, "jane.doe@example.com", "Acme"));
    }
}
