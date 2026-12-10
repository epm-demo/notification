package com.platform.notification.service.payload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.platform.notification.event.UnprocessableEventException;
import com.platform.notification.support.PayloadReading;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderRejectedPayloadTest {

    private static final String ORDER_ID = "e4f7c2a9-1b3d-4e6f-8a0c-5d9b2f7e1c34";
    private static final String CLIENT_ID = "5d2b7e64-0c1f-4a8e-b3f9-7a6c2e9d1b40";

    @Test
    void read_shouldExposeOrderIdAndReason_whenBothPresent() {
        var payload = PayloadReading.read(rejected("\"" + ORDER_ID + "\"", "\"Unknown product\""),
                OrderRejectedPayload.class);

        assertThat(payload.orderId()).contains(UUID.fromString(ORDER_ID));
        assertThat(payload.sourceOrderId()).isEqualTo("SF-2026-000318");
        assertThat(payload.clientId()).isEqualTo(UUID.fromString(CLIENT_ID));
        assertThat(payload.reason()).contains("Unknown product");
    }

    @Test
    void read_shouldReturnEmptyOrderIdAndReason_whenBothNull() {
        var payload = PayloadReading.read(rejected("null", "null"), OrderRejectedPayload.class);

        assertThat(payload.orderId()).isEmpty();
        assertThat(payload.reason()).isEmpty();
    }

    @Test
    void reason_shouldBeEmpty_whenReasonIsBlank() {
        var payload = PayloadReading.read(rejected("null", "\"  \""), OrderRejectedPayload.class);

        assertThat(payload.reason()).isEmpty();
    }

    @Test
    void read_shouldThrowUnprocessable_whenSourceOrderIdIsBlank() {
        var json = "{\"orderId\":null,\"sourceOrderId\":\" \",\"clientId\":\"%s\",\"reason\":null}"
                .formatted(CLIENT_ID);

        assertThatThrownBy(() -> PayloadReading.read(json, OrderRejectedPayload.class))
                .isInstanceOf(UnprocessableEventException.class)
                .hasMessageContaining("sourceOrderId");
    }

    @Test
    void read_shouldThrowUnprocessable_whenClientIdIsMissing() {
        var json = "{\"orderId\":null,\"sourceOrderId\":\"SF-2026-000318\",\"reason\":null}";

        assertThatThrownBy(() -> PayloadReading.read(json, OrderRejectedPayload.class))
                .isInstanceOf(UnprocessableEventException.class)
                .hasMessageContaining("clientId");
    }

    private static String rejected(String orderIdJson, String reasonJson) {
        return "{\"orderId\":%s,\"sourceOrderId\":\"SF-2026-000318\",\"clientId\":\"%s\",\"reason\":%s}"
                .formatted(orderIdJson, CLIENT_ID, reasonJson);
    }
}
