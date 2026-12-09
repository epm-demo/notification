package com.platform.notification.service.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.support.NotificationFixtures;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderRejectedNotificationTest {

    private static final String ORDER_REFERENCE = "SF-2026-000318";

    private final NotificationTexts texts = NotificationFixtures.englishTexts();

    @Test
    void compose_shouldIncludeReason_whenReasonPresent() {
        var notification = new OrderRejectedNotification(UUID.randomUUID(), ORDER_REFERENCE, "Out of season");

        var message = notification.compose(texts);

        assertThat(message.subject()).isEqualTo("Order SF-2026-000318 rejected");
        assertThat(message.body())
                .isEqualTo("Your order SF-2026-000318 has been rejected.\nReason: Out of season");
    }

    @Test
    void compose_shouldOmitReason_whenReasonAbsent() {
        var notification = new OrderRejectedNotification(UUID.randomUUID(), ORDER_REFERENCE);

        var message = notification.compose(texts);

        assertThat(message.subject()).isEqualTo("Order SF-2026-000318 rejected");
        assertThat(message.body()).isEqualTo("Your order SF-2026-000318 has been rejected.");
    }

    @Test
    void compose_shouldKeepReasonLiteral_whenReasonContainsFormatCharacters() {
        var reason = "Price {0} isn't valid";
        var notification = new OrderRejectedNotification(UUID.randomUUID(), ORDER_REFERENCE, reason);

        var message = notification.compose(texts);

        assertThat(message.body()).endsWith("Reason: " + reason);
    }
}
