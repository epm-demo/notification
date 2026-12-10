package com.platform.notification.event.clientchanged;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.platform.notification.support.AwsFixture.Recipient;
import com.platform.notification.support.EventMessages;
import com.platform.notification.support.IntegrationTest;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ClientChangedConsumerIT extends IntegrationTest {

    @Test
    void consume_shouldStoreRecipient_whenClientChanged() {
        var clientId = UUID.randomUUID().toString();

        bus.publish("ClientChanged", EventMessages.clientChanged(clientId, "Acme", "first@example.com"));

        assertThat(awaitRecipient(clientId, "first@example.com"))
                .isEqualTo(new Recipient(clientId, "EMAIL", "first@example.com", "Acme"));
    }

    @Test
    void consume_shouldOverwriteRecipient_whenClientChangedTwice() {
        var clientId = UUID.randomUUID().toString();
        bus.publish("ClientChanged", EventMessages.clientChanged(clientId, "Acme", "first@example.com"));
        awaitRecipient(clientId, "first@example.com");

        bus.publish("ClientChanged", EventMessages.clientChanged(clientId, "Acme Ltd", "second@example.com"));

        assertThat(awaitRecipient(clientId, "second@example.com"))
                .isEqualTo(new Recipient(clientId, "EMAIL", "second@example.com", "Acme Ltd"));
    }

    private Recipient awaitRecipient(String clientId, String address) {
        return await().atMost(DELIVERY_TIMEOUT)
                .pollInterval(POLL_INTERVAL)
                .until(() -> aws.findRecipient(clientId, "EMAIL"), found -> isStored(found, address))
                .orElseThrow();
    }

    private static boolean isStored(Optional<Recipient> found, String address) {
        return found.map(recipient -> recipient.address().equals(address)).orElse(false);
    }
}
