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
        var sourceOrderId = UUID.randomUUID().toString();
        var shortId = sourceOrderId.substring(sourceOrderId.length() - 8);
        var address = EventMessages.uniqueAddress(clientId);
        putEmailRecipient(clientId, address);

        bus.publish("OrderAccepted", orderAccepted(sourceOrderId, clientId));

        var email = awaitEmailTo(address);
        assertThat(email.source()).isEqualTo(AwsFixture.SENDER_ADDRESS);
        assertThat(email.toAddresses()).containsExactly(address);
        assertThat(email.subject()).isEqualTo("Order " + shortId + " accepted");
        assertThat(email.body()).isEqualTo(
                "Your order " + shortId + " has been accepted.\nLines: 2\nTotal: 20550.00");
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

    private static String orderAccepted(String sourceOrderId, String clientId) {
        return EventMessages.envelope("OrderAccepted", """
                {"orderId":"e4f7c2a9-1b3d-4e6f-8a0c-5d9b2f7e1c34","sourceOrderId":"%s","clientId":"%s","lines":[\
                {"productId":"3c8a1f52-7d4e-4b19-a6c2-8e0f5d3b7a91","unitName":"box","coefficient":"12",\
                "quantity":"2","unitPrice":"10200.00"},\
                {"productId":"3c8a1f52-7d4e-4b19-a6c2-8e0f5d3b7a91","unitName":"box","coefficient":"12",\
                "quantity":"1.5","unitPrice":"100.00"}]}""".formatted(sourceOrderId, clientId));
    }
}
