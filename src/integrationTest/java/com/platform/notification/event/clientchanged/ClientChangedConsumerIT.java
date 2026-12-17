package com.platform.notification.event.clientchanged;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.recipient.EmailContact;
import com.platform.notification.entities.recipient.NotificationPreferences;
import com.platform.notification.entities.recipient.Recipient;
import com.platform.notification.entities.recipient.TelegramContact;
import com.platform.notification.entities.telegram.LinkStatus;
import com.platform.notification.repositories.LoginLinkRepository;
import com.platform.notification.repositories.PreferencesRepository;
import com.platform.notification.repositories.RecipientRepository;
import com.platform.notification.repositories.TelegramLinkRepository;
import com.platform.notification.service.notification.NotificationKind;
import com.platform.notification.support.AwsFixture.EmailRecipient;
import com.platform.notification.support.EventMessages;
import com.platform.notification.support.IntegrationTest;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ClientChangedConsumerIT extends IntegrationTest {

    @Autowired
    private RecipientRepository recipients;

    @Autowired
    private LoginLinkRepository loginLinks;

    @Autowired
    private PreferencesRepository preferences;

    @Autowired
    private TelegramLinkRepository telegramLinks;

    @Test
    void consume_shouldStoreRecipient_whenClientChanged() {
        var clientId = UUID.randomUUID().toString();

        bus.publish("ClientChanged", EventMessages.clientChanged(clientId, "Acme", "first@example.com"));

        assertThat(awaitRecipient(clientId, "first@example.com"))
                .isEqualTo(new EmailRecipient(clientId, "first@example.com", "Acme"));
    }

    @Test
    void consume_shouldOverwriteRecipient_whenClientChangedTwice() {
        var clientId = UUID.randomUUID().toString();
        bus.publish("ClientChanged", EventMessages.clientChanged(clientId, "Acme", "first@example.com"));
        awaitRecipient(clientId, "first@example.com");

        bus.publish("ClientChanged", EventMessages.clientChanged(clientId, "Acme Ltd", "second@example.com"));

        assertThat(awaitRecipient(clientId, "second@example.com"))
                .isEqualTo(new EmailRecipient(clientId, "second@example.com", "Acme Ltd"));
    }

    @Test
    void consume_shouldKeepLoginPreferencesAndTelegram_whenClientChangedArrivesAfterThem() {
        var clientId = UUID.randomUUID();
        var subject = UUID.randomUUID().toString();
        var storedPreferences = new NotificationPreferences(Map.of(NotificationKind.REPORT_READY, Channel.TELEGRAM));
        var chat = new TelegramContact(42, "Jane Doe", LinkStatus.LINKED, Instant.parse("2026-03-01T12:00:00Z"));
        loginLinks.save(subject, clientId);
        preferences.save(clientId, storedPreferences);
        telegramLinks.save(clientId, chat);

        bus.publish("ClientChanged", EventMessages.clientChanged(clientId.toString(), "Acme", "first@example.com"));

        awaitRecipient(clientId.toString(), "first@example.com");
        assertThat(recipients.findByClientId(clientId)).contains(new Recipient(clientId, "Acme",
                Map.of(Channel.EMAIL, new EmailContact("first@example.com"), Channel.TELEGRAM, chat),
                storedPreferences));
        assertThat(loginLinks.findClientIds(subject)).containsExactly(clientId);
    }

    private EmailRecipient awaitRecipient(String clientId, String address) {
        return await().atMost(DELIVERY_TIMEOUT)
                .pollInterval(POLL_INTERVAL)
                .until(() -> aws.findRecipient(clientId), found -> isStored(found, address))
                .orElseThrow();
    }

    private static boolean isStored(Optional<EmailRecipient> found, String address) {
        return found.map(recipient -> recipient.address().equals(address)).orElse(false);
    }
}
