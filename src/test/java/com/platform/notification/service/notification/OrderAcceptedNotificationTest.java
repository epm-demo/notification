package com.platform.notification.service.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.support.NotificationFixtures;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OrderAcceptedNotificationTest {

    private static final UUID CLIENT_ID = UUID.fromString("5d2b7e64-0c1f-4a8e-b3f9-7a6c2e9d1b40");
    private static final UUID ORDER_ID = UUID.fromString("e4f7c2a9-1b3d-4e6f-8a0c-5d9b2f7e1c34");

    private final NotificationTexts texts = NotificationFixtures.englishTexts();

    @Test
    void compose_shouldShowOrderIdLineCountAndTotal_whenOrderHasLines() {
        var notification = new OrderAcceptedNotification(CLIENT_ID, ORDER_ID, 3, new BigDecimal("20500.00"), "KZT");

        var message = notification.compose(texts);

        assertThat(message.subject()).isEqualTo("Order " + ORDER_ID + " accepted");
        assertThat(message.body()).isEqualTo(
                "Your order " + ORDER_ID + " has been accepted.\nLines: 3\nTotal: 20500.00 KZT");
    }

    @ParameterizedTest(name = "{0} is shown as {1}")
    @CsvSource({
            "150.000, 150.00",
            "20500, 20500.00",
            "10.005, 10.01",
            "10.0049, 10.00"
    })
    void compose_shouldShowTotalWithTwoDecimalsRoundedHalfUp_whenTotalHasAnyScale(String total, String shown) {
        var notification = new OrderAcceptedNotification(CLIENT_ID, ORDER_ID, 1, new BigDecimal(total), "KZT");

        var body = notification.compose(texts).body();

        assertThat(body).endsWith("Total: " + shown + " KZT");
    }
}
