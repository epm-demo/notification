package com.platform.notification.repositories;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.recipient.Recipient;
import com.platform.notification.support.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class RecipientRepositoryIT extends IntegrationTest {

    @Autowired
    private RecipientRepository repository;

    @Test
    void findByClientId_shouldReturnThatClientsRecipient_whenOtherClientsExist() {
        var clientId = UUID.randomUUID();
        var recipient = new Recipient(clientId, Channel.EMAIL, "known@example.com", "Acme");
        repository.save(new Recipient(UUID.randomUUID(), Channel.EMAIL, "other@example.com", "Other"));
        repository.save(recipient);

        assertThat(repository.findByClientId(clientId)).contains(recipient);
    }

    @Test
    void findByClientId_shouldReturnEmpty_whenClientIsUnknown() {
        assertThat(repository.findByClientId(UUID.randomUUID())).isEmpty();
    }
}
