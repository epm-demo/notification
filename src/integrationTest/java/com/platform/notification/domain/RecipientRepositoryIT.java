package com.platform.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.domain.recipient.Channel;
import com.platform.notification.domain.recipient.Recipient;
import com.platform.notification.domain.recipient.RecipientRepository;
import com.platform.notification.support.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class RecipientRepositoryIT extends IntegrationTest {

    @Autowired
    private RecipientRepository repository;

    @Test
    void save_shouldStoreRecipient_whenRecipientIsNew() {
        var recipient = new Recipient(UUID.randomUUID(), Channel.EMAIL, "first@example.com", "Acme");

        repository.save(recipient);

        assertThat(repository.find(recipient.clientId(), Channel.EMAIL)).contains(recipient);
    }

    @Test
    void save_shouldOverwriteRecipient_whenSavedTwice() {
        var clientId = UUID.randomUUID();
        repository.save(new Recipient(clientId, Channel.EMAIL, "first@example.com", "Acme"));
        var updated = new Recipient(clientId, Channel.EMAIL, "second@example.com", "Acme Ltd");

        repository.save(updated);

        assertThat(repository.find(clientId, Channel.EMAIL)).contains(updated);
    }

    @Test
    void find_shouldReturnEmpty_whenRecipientMissing() {
        assertThat(repository.find(UUID.randomUUID(), Channel.EMAIL)).isEmpty();
    }
}
