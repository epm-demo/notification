package com.platform.notification.repositories;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.support.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class RecipientRepositoryIT extends IntegrationTest {

    @Autowired
    private RecipientRepository repository;

    @Autowired
    private LoginLinkRepository loginLinks;

    @Test
    void findByClientId_shouldReturnEmpty_whenClientIsUnknown() {
        assertThat(repository.findByClientId(UUID.randomUUID())).isEmpty();
    }

    @Test
    void findByClientId_shouldReturnEmpty_whenOnlyLoginIsLinkedSoFar() {
        var clientId = UUID.randomUUID();
        loginLinks.save(UUID.randomUUID().toString(), clientId);

        assertThat(repository.findByClientId(clientId)).isEmpty();
    }
}
