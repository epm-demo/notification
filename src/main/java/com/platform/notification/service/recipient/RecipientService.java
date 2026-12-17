package com.platform.notification.service.recipient;

import com.platform.notification.entities.recipient.EmailContact;
import com.platform.notification.repositories.RecipientRepository;
import com.platform.notification.service.payload.ClientChangedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RecipientService {

    private final RecipientRepository recipientRepository;

    public void save(ClientChangedPayload client) {
        recipientRepository.saveClientDetails(client.clientId(), client.name(), new EmailContact(client.email()));
    }
}
