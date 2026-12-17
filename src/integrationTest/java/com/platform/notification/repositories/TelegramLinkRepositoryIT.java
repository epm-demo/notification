package com.platform.notification.repositories;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.entities.recipient.TelegramContact;
import com.platform.notification.entities.telegram.LinkStatus;
import com.platform.notification.support.IntegrationTest;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class TelegramLinkRepositoryIT extends IntegrationTest {

    private static final long OLD_CHAT_ID = 111;
    private static final long NEW_CHAT_ID = 222;

    @Autowired
    private TelegramLinkRepository repository;

    @Test
    void markBlocked_shouldReturnFalseAndKeepLink_whenChatIdDiffers() {
        var clientId = UUID.randomUUID();
        var newChat = new TelegramContact(NEW_CHAT_ID, "Jane Doe", LinkStatus.LINKED, Instant.now());
        repository.save(clientId, newChat);

        var isMarked = repository.markBlocked(clientId, OLD_CHAT_ID);

        assertThat(isMarked).isFalse();
        assertThat(repository.find(clientId)).contains(newChat);
    }
}
