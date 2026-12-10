package com.platform.notification.service.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.support.NotificationFixtures;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderAcceptedNotificationTest {

    private final NotificationTexts texts = NotificationFixtures.englishTexts();

    @Test
    void compose_shouldShowOrderIdLineCountAndTotal_whenOrderHasLines() {
        var orderId = UUID.randomUUID();
        var notification = new OrderAcceptedNotification(
                UUID.randomUUID(), orderId, 3, new BigDecimal("20500.00"), "KZT");

        var message = notification.compose(texts);

        assertThat(message.subject()).isEqualTo("Order " + orderId + " accepted");
        assertThat(message.body()).isEqualTo(
                "Your order " + orderId + " has been accepted.\nLines: 3\nTotal: 20500.00 KZT");
    }

    @Test
    void compose_shouldShowTwoDecimals_whenTotalHasThreeDecimals() {
        var fractionalLineTotal = new BigDecimal("1.5").multiply(new BigDecimal("100.00"));

        assertThat(bodyFor(fractionalLineTotal)).endsWith("Total: 150.00 KZT");
    }

    @Test
    void compose_shouldShowTwoDecimals_whenTotalIsWhole() {
        assertThat(bodyFor(new BigDecimal("20500"))).endsWith("Total: 20500.00 KZT");
    }

    @Test
    void compose_shouldRoundHalfUp_whenTotalEndsInHalfCent() {
        assertThat(bodyFor(new BigDecimal("10.005"))).endsWith("Total: 10.01 KZT");
    }

    @Test
    void compose_shouldRoundDown_whenTotalIsBelowHalfCent() {
        assertThat(bodyFor(new BigDecimal("10.0049"))).endsWith("Total: 10.00 KZT");
    }

    @Test
    void kind_shouldBeOrderAccepted_whenCreated() {
        var notification = new OrderAcceptedNotification(
                UUID.randomUUID(), UUID.randomUUID(), 1, BigDecimal.ONE, "KZT");

        assertThat(notification.kind()).isEqualTo(NotificationKind.ORDER_ACCEPTED);
    }

    private String bodyFor(BigDecimal totalAmount) {
        var notification = new OrderAcceptedNotification(UUID.randomUUID(), UUID.randomUUID(), 1, totalAmount, "KZT");
        return notification.compose(texts).body();
    }
}
