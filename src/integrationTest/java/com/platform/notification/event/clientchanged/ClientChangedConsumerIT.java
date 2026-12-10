package com.platform.notification.event.clientchanged;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.platform.notification.support.AwsFixture.Recipient;
import com.platform.notification.support.IntegrationTest;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class ClientChangedConsumerIT extends IntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    @Test
    void consume_shouldStoreRecipient_whenClientChanged() {
        var clientId = UUID.randomUUID().toString();

        bus.publish("ClientChanged", clientChanged(clientId, "Acme", "first@example.com"));

        assertThat(awaitRecipient(clientId, "first@example.com"))
                .isEqualTo(new Recipient(clientId, "EMAIL", "first@example.com", "Acme"));
    }

    @Test
    void consume_shouldOverwriteRecipient_whenClientChangedTwice() {
        var clientId = UUID.randomUUID().toString();
        bus.publish("ClientChanged", clientChanged(clientId, "Acme", "first@example.com"));
        awaitRecipient(clientId, "first@example.com");

        bus.publish("ClientChanged", clientChanged(clientId, "Acme Ltd", "second@example.com"));

        assertThat(awaitRecipient(clientId, "second@example.com"))
                .isEqualTo(new Recipient(clientId, "EMAIL", "second@example.com", "Acme Ltd"));
    }

    @Test
    void consume_shouldNotLogEmail_whenClientChanged(CapturedOutput output) {
        var clientId = UUID.randomUUID().toString();
        var email = "private-" + clientId + "@example.com";

        bus.publish("ClientChanged", clientChanged(clientId, "Acme", email));

        awaitRecipient(clientId, email);
        assertThat(output.getAll()).contains(clientId).doesNotContain(email);
    }

    private Recipient awaitRecipient(String clientId, String address) {
        return await().atMost(TIMEOUT)
                .pollInterval(Duration.ofMillis(200))
                .until(() -> aws.findRecipient(clientId, "EMAIL"), found -> isStored(found, address))
                .orElseThrow();
    }

    private static boolean isStored(Optional<Recipient> found, String address) {
        return found.map(recipient -> recipient.address().equals(address)).orElse(false);
    }

    private static String clientChanged(String clientId, String name, String email) {
        return ("{\"eventId\":\"%s\",\"eventType\":\"ClientChanged\",\"version\":1,"
                + "\"occurredAt\":\"2026-01-01T10:00:00Z\",\"payload\":{\"clientId\":\"%s\",\"name\":\"%s\","
                + "\"email\":\"%s\",\"priceTypeId\":\"%s\"}}")
                .formatted(UUID.randomUUID(), clientId, name, email, UUID.randomUUID());
    }
}
