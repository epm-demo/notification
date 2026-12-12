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
    private static final String ORDER_REFERENCE = "a1b2c3d4";

    private final NotificationTexts texts = NotificationFixtures.englishTexts();

    @Test
    void compose_shouldShowOrderReferenceLineCountAndTotal_whenOrderHasLines() {
        var notification = new OrderAcceptedNotification(CLIENT_ID, ORDER_REFERENCE, 3, new BigDecimal("20500.00"));

        var message = notification.compose(texts);

        assertThat(message.subject()).isEqualTo("Order a1b2c3d4 accepted");
        assertThat(message.body()).isEqualTo(
                "Your order a1b2c3d4 has been accepted.\nLines: 3\nTotal: 20500.00");
    }

    @ParameterizedTest(name = "{0} is shown as {1}")
    @CsvSource({
            "150.000, 150.00",
            "20500, 20500.00",
            "10.005, 10.01",
            "10.0049, 10.00"
    })
    void compose_shouldShowTotalWithTwoDecimalsRoundedHalfUp_whenTotalHasAnyScale(String total, String shown) {
        var notification = new OrderAcceptedNotification(CLIENT_ID, ORDER_REFERENCE, 1, new BigDecimal(total));

        var body = notification.compose(texts).body();

        assertThat(body).endsWith("Total: " + shown);
    }
}
