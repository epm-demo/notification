package com.platform.notification.event.orderrejected;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.support.EventMessages;
import com.platform.notification.support.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderRejectedConsumerIT extends IntegrationTest {

    private static final String SOURCE_ORDER_ID = UUID.randomUUID().toString();
    private static final String SHORT_ORDER_ID = SOURCE_ORDER_ID.substring(SOURCE_ORDER_ID.length() - 8);

    @Test
    void consume_shouldEmailReason_whenReasonPresent() {
        var clientId = UUID.randomUUID().toString();
        var orderId = UUID.randomUUID().toString();
        var address = EventMessages.uniqueAddress(clientId);
        putEmailRecipient(clientId, address);

        bus.publish("OrderRejected", orderRejected("\"" + orderId + "\"", clientId, "Out of season"));

        var email = awaitEmailTo(address);
        assertThat(email.subject()).isEqualTo("Order " + SHORT_ORDER_ID + " rejected");
        assertThat(email.body())
                .isEqualTo("Your order " + SHORT_ORDER_ID + " has been rejected.\nReason: Out of season");
    }

    @Test
    void consume_shouldEmailSourceOrderId_whenOrderIdAbsentAndClientKnown() {
        var clientId = UUID.randomUUID().toString();
        var address = EventMessages.uniqueAddress(clientId);
        putEmailRecipient(clientId, address);

        bus.publish("OrderRejected", orderRejected("null", clientId, "Unknown product"));

        var email = awaitEmailTo(address);
        assertThat(email.subject()).isEqualTo("Order " + SHORT_ORDER_ID + " rejected");
        assertThat(email.body())
                .isEqualTo("Your order " + SHORT_ORDER_ID + " has been rejected.\nReason: Unknown product");
    }

    @Test
    void consume_shouldAcknowledgeWithoutEmail_whenOrderIdAbsentAndClientUnknown() {
        var clientId = UUID.randomUUID().toString();
        var address = EventMessages.uniqueAddress(clientId);

        bus.publish("OrderRejected", orderRejected("null", clientId, "Unknown client " + clientId));

        awaitNotificationQueueDrained();
        assertThat(emails.sentTo(address)).isEmpty();
    }

    private static String orderRejected(String orderIdJson, String clientId, String reason) {
        return EventMessages.envelope("OrderRejected", """
                {"orderId":%s,"sourceOrderId":"%s","clientId":"%s","reason":"%s"}"""
                .formatted(orderIdJson, SOURCE_ORDER_ID, clientId, reason));
    }
}
