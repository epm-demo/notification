package com.platform.notification.event.clientloginlinked;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.platform.notification.repositories.LoginLinkRepository;
import com.platform.notification.support.Caller;
import com.platform.notification.support.EventMessages;
import com.platform.notification.support.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ClientLoginLinkedConsumerIT extends IntegrationTest {

    @Autowired
    private LoginLinkRepository loginLinks;

    @Test
    void consume_shouldMapLoginToClient_whenClientLoginLinked() {
        var clientId = UUID.randomUUID();
        var subject = UUID.randomUUID().toString();

        bus.publish("ClientLoginLinked", EventMessages.clientLoginLinked(clientId.toString(), subject));

        await().atMost(DELIVERY_TIMEOUT)
                .pollInterval(POLL_INTERVAL)
                .untilAsserted(() -> assertThat(loginLinks.findClientIds(subject)).containsExactly(clientId));
    }

    @Test
    void consume_shouldKeepSingleMapping_whenEventDeliveredTwice() {
        var clientId = UUID.randomUUID();
        var subject = UUID.randomUUID().toString();
        var event = EventMessages.clientLoginLinked(clientId.toString(), subject);

        bus.publish("ClientLoginLinked", event);
        bus.publish("ClientLoginLinked", event);

        awaitNotificationQueueDrained();
        assertThat(loginLinks.findClientIds(subject)).containsExactly(clientId);
    }

    @Test
    void settings_shouldResolveCaller_whenLoginLinkedByEvent() {
        var clientId = UUID.randomUUID();
        var subject = UUID.randomUUID().toString();
        bus.publish("ClientLoginLinked", EventMessages.clientLoginLinked(clientId.toString(), subject));
        await().atMost(DELIVERY_TIMEOUT).until(() -> !loginLinks.findClientIds(subject).isEmpty());

        var response = mvc.get()
                .uri("/settings")
                .with(new Caller(clientId, subject)
                        .token())
                .exchange();

        assertThat(response).hasStatusOk();
    }
}
