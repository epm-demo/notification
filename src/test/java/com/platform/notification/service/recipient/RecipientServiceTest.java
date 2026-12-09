package com.platform.notification.service.recipient;

import static org.mockito.Mockito.verify;

import com.platform.notification.domain.recipient.Channel;
import com.platform.notification.domain.recipient.Recipient;
import com.platform.notification.domain.recipient.RecipientRepository;
import com.platform.notification.service.payload.ClientChangedPayload;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RecipientServiceTest {

    @Mock
    private RecipientRepository recipientRepository;

    @InjectMocks
    private RecipientService recipientService;

    @Test
    void save_shouldStoreEmailRecipient_whenClientChanges() {
        var clientId = UUID.randomUUID();
        var client = new ClientChangedPayload(clientId, "Acme", "jane.doe@example.com", UUID.randomUUID());

        recipientService.save(client);

        verify(recipientRepository)
                .save(new Recipient(clientId, Channel.EMAIL, "jane.doe@example.com", "Acme"));
    }
}
