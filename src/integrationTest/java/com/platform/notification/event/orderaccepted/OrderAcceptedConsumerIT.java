package com.platform.notification.event.orderaccepted;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.platform.notification.support.AwsFixture;
import com.platform.notification.support.EventMessages;
import com.platform.notification.support.IntegrationTest;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class OrderAcceptedConsumerIT extends IntegrationTest {

    private static final Duration NO_EMAIL_PERIOD = Duration.ofSeconds(2);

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
    void consume_shouldRedeliverUntilClientKnown_whenRecipientMissing(CapturedOutput output) {
        var clientId = UUID.randomUUID().toString();
        var address = EventMessages.uniqueAddress(clientId);
        bus.publish("OrderAccepted", orderAccepted(UUID.randomUUID().toString(), clientId));
        await().atMost(DELIVERY_TIMEOUT).until(() -> isRecipientNotFoundLogged(output, clientId));
        await().during(NO_EMAIL_PERIOD)
                .atMost(NO_EMAIL_PERIOD.multipliedBy(2))
                .until(() -> emails.sentTo(address).isEmpty());

        bus.publish("ClientChanged", EventMessages.clientChanged(clientId, address));

        assertThat(awaitEmailTo(address).subject()).endsWith(" accepted");
    }

    private static boolean isRecipientNotFoundLogged(CapturedOutput output, String clientId) {
        return output.getAll()
                .lines()
                .anyMatch(line -> line.contains("RECIPIENT_NOT_FOUND") && line.contains(clientId));
    }

    private static String orderAccepted(String orderId, String clientId) {
        return EventMessages.envelope("OrderAccepted", ("{\"orderId\":\"%s\",\"sourceOrderId\":\"SF-2026-000318\","
                + "\"clientId\":\"%s\",\"currency\":\"KZT\",\"lines\":[%s,%s]}")
                .formatted(orderId, clientId, line("2", "10200.00"), line("1.5", "100.00")));
    }

    private static String line(String quantity, String unitPrice) {
        return ("{\"productId\":\"%s\",\"unitName\":\"box\",\"coefficient\":\"12\",\"quantity\":\"%s\","
                + "\"unitPrice\":\"%s\"}").formatted(UUID.randomUUID(), quantity, unitPrice);
    }
}
