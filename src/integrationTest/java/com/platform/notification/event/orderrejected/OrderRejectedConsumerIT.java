package com.platform.notification.event.orderrejected;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.platform.notification.support.EventMessages;
import com.platform.notification.support.IntegrationTest;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderRejectedConsumerIT extends IntegrationTest {

    private static final String SOURCE_ORDER_ID = "SF-2026-000318";
    private static final Duration REDELIVERY_WINDOW = Duration.ofSeconds(30);

    @Test
    void consume_shouldEmailReason_whenReasonPresent() {
        var clientId = UUID.randomUUID().toString();
        var orderId = UUID.randomUUID().toString();
        var address = EventMessages.uniqueAddress(clientId);
        putEmailRecipient(clientId, address);

        bus.publish("OrderRejected", orderRejected("\"" + orderId + "\"", clientId, "\"Out of season\""));

        var email = awaitEmailTo(address);
        assertThat(email.subject()).isEqualTo("Order " + orderId + " rejected");
        assertThat(email.body()).isEqualTo("Your order " + orderId + " has been rejected.\nReason: Out of season");
    }

    @Test
    void consume_shouldEmailWithoutReason_whenReasonAbsent() {
        var clientId = UUID.randomUUID().toString();
        var orderId = UUID.randomUUID().toString();
        var address = EventMessages.uniqueAddress(clientId);
        putEmailRecipient(clientId, address);

        bus.publish("OrderRejected", orderRejected("\"" + orderId + "\"", clientId, "null"));

        var email = awaitEmailTo(address);
        assertThat(email.body()).isEqualTo("Your order " + orderId + " has been rejected.");
    }

    @Test
    void consume_shouldEmailSourceOrderId_whenOrderIdAbsentAndClientKnown() {
        var clientId = UUID.randomUUID().toString();
        var address = EventMessages.uniqueAddress(clientId);
        putEmailRecipient(clientId, address);

        bus.publish("OrderRejected", orderRejected("null", clientId, "\"Unknown product\""));

        var email = awaitEmailTo(address);
        assertThat(email.subject()).isEqualTo("Order " + SOURCE_ORDER_ID + " rejected");
        assertThat(email.body())
                .isEqualTo("Your order " + SOURCE_ORDER_ID + " has been rejected.\nReason: Unknown product");
        assertThat(emails.sentTo(address)).hasSize(1);
    }

    @Test
    void consume_shouldAcknowledgeWithoutEmail_whenOrderWasNeverStoredForUnknownClient() {
        var clientId = UUID.randomUUID().toString();
        var address = EventMessages.uniqueAddress(clientId);
        var body = orderRejected("null", clientId, "\"Unknown client " + clientId + "\"");

        bus.publish("OrderRejected", body);

        await().during(REDELIVERY_WINDOW)
                .atMost(REDELIVERY_WINDOW.plus(DELIVERY_TIMEOUT))
                .pollInterval(POLL_INTERVAL)
                .untilAsserted(() -> {
                    assertThat(emails.sentTo(address)).isEmpty();
                    assertThat(bus.peekDeadLetterBodies()).doesNotContain(body);
                });
    }

    private static String orderRejected(String orderIdJson, String clientId, String reasonJson) {
        return EventMessages.envelope("OrderRejected",
                "{\"orderId\":%s,\"sourceOrderId\":\"%s\",\"clientId\":\"%s\",\"reason\":%s}"
                        .formatted(orderIdJson, SOURCE_ORDER_ID, clientId, reasonJson));
    }
}
