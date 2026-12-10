package com.platform.notification.event.orderaccepted;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.platform.notification.support.AwsFixture;
import com.platform.notification.support.EventMessages;
import com.platform.notification.support.IntegrationTest;
import com.platform.notification.support.MessageBus;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderAcceptedConsumerIT extends IntegrationTest {

    private static final Duration UNSETTLED_OBSERVATION = Duration.ofSeconds(3);

    @Test
    void consume_shouldEmailOrderSummary_whenOrderAccepted() {
        var clientId = UUID.randomUUID().toString();
        var orderId = UUID.randomUUID().toString();
        var address = EventMessages.uniqueAddress(clientId);
        putEmailRecipient(clientId, address);

        bus.publish("OrderAccepted", orderAccepted(orderId, clientId));

        var email = awaitEmailTo(address);
        assertThat(email.source()).isEqualTo(AwsFixture.SENDER_ADDRESS);
        assertThat(email.toAddresses()).containsExactly(address);
        assertThat(email.subject()).isEqualTo("Order " + orderId + " accepted");
        assertThat(email.body()).isEqualTo(
                "Your order " + orderId + " has been accepted.\nLines: 2\nTotal: 20550.00 KZT");
    }

    @Test
    void consume_shouldRedeliverUntilClientKnown_whenRecipientMissing() {
        var clientId = UUID.randomUUID().toString();
        var address = EventMessages.uniqueAddress(clientId);
        bus.publish("OrderAccepted", orderAccepted(UUID.randomUUID().toString(), clientId));
        await().during(UNSETTLED_OBSERVATION)
                .atMost(QUEUE_SETTLE_TIMEOUT)
                .pollInterval(POLL_INTERVAL)
                .until(() -> !bus.isDrained(MessageBus.NOTIFICATION_QUEUE) && emails.sentTo(address).isEmpty());

        bus.publish("ClientChanged", EventMessages.clientChanged(clientId, address));

        assertThat(awaitEmailTo(address).subject()).endsWith(" accepted");
    }

    private static String orderAccepted(String orderId, String clientId) {
        return EventMessages.envelope("OrderAccepted", """
                {"orderId":"%s","sourceOrderId":"SF-2026-000318","clientId":"%s","currency":"KZT","lines":[\
                {"productId":"3c8a1f52-7d4e-4b19-a6c2-8e0f5d3b7a91","unitName":"box","coefficient":"12",\
                "quantity":"2","unitPrice":"10200.00"},\
                {"productId":"3c8a1f52-7d4e-4b19-a6c2-8e0f5d3b7a91","unitName":"box","coefficient":"12",\
                "quantity":"1.5","unitPrice":"100.00"}]}""".formatted(orderId, clientId));
    }
}
