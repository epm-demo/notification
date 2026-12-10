package com.platform.notification.service.payload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.platform.notification.event.UnprocessableEventException;
import com.platform.notification.support.PayloadReading;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderAcceptedPayloadTest {

    private static final String ORDER_ID = "e4f7c2a9-1b3d-4e6f-8a0c-5d9b2f7e1c34";
    private static final String CLIENT_ID = "5d2b7e64-0c1f-4a8e-b3f9-7a6c2e9d1b40";
    private static final String SOURCE_ORDER_ID_FIELD = "\"sourceOrderId\":\"SF-2026-000318\",";

    @Test
    void read_shouldReturnPayload_whenPayloadMatchesContract() {
        var payload = PayloadReading.read(order(SOURCE_ORDER_ID_FIELD, "KZT", line("2", "10200.00")),
                OrderAcceptedPayload.class);

        assertThat(payload).isEqualTo(new OrderAcceptedPayload(UUID.fromString(ORDER_ID),
                UUID.fromString(CLIENT_ID), "KZT", List.of(new OrderLinePayload("2", "10200.00"))));
    }

    @Test
    void totalAmount_shouldSumQuantityTimesUnitPrice_whenOrderHasLines() {
        var payload = PayloadReading.read(
                order(SOURCE_ORDER_ID_FIELD, "KZT", line("2", "10200.00") + "," + line("1.5", "100.00")),
                OrderAcceptedPayload.class);

        assertThat(payload.totalAmount()).isEqualByComparingTo(new BigDecimal("20550"));
    }

    @Test
    void read_shouldAccept_whenUnusedLineFieldsAreMalformed() {
        var malformedLine = "{\"productId\":\"not-a-uuid\",\"unitName\":\"\",\"coefficient\":\"twelve\","
                + "\"quantity\":\"2\",\"unitPrice\":\"10.00\"}";

        var payload = PayloadReading.read(order(SOURCE_ORDER_ID_FIELD, "KZT", malformedLine),
                OrderAcceptedPayload.class);

        assertThat(payload.lines()).containsExactly(new OrderLinePayload("2", "10.00"));
    }

    @Test
    void read_shouldAccept_whenUnusedFieldsAreMissing() {
        var bareLine = "{\"quantity\":\"2\",\"unitPrice\":\"10.00\"}";

        var payload = PayloadReading.read(order("", "KZT", bareLine), OrderAcceptedPayload.class);

        assertThat(payload.orderId()).isEqualTo(UUID.fromString(ORDER_ID));
        assertThat(payload.lines()).containsExactly(new OrderLinePayload("2", "10.00"));
    }

    @Test
    void read_shouldAccept_whenSourceOrderIdIsMalformed() {
        var payload = PayloadReading.read(order("\"sourceOrderId\":{\"unexpected\":true},", "KZT", line("1", "1.00")),
                OrderAcceptedPayload.class);

        assertThat(payload.clientId()).isEqualTo(UUID.fromString(CLIENT_ID));
    }

    @Test
    void read_shouldThrowUnprocessable_whenLinesAreEmpty() {
        var json = order(SOURCE_ORDER_ID_FIELD, "KZT", "");

        assertThatThrownBy(() -> PayloadReading.read(json, OrderAcceptedPayload.class))
                .isInstanceOf(UnprocessableEventException.class)
                .hasMessageContaining("lines");
    }

    @Test
    void read_shouldThrowUnprocessable_whenCurrencyIsNotIsoCode() {
        var json = order(SOURCE_ORDER_ID_FIELD, "tenge", line("1", "1.00"));

        assertThatThrownBy(() -> PayloadReading.read(json, OrderAcceptedPayload.class))
                .isInstanceOf(UnprocessableEventException.class)
                .hasMessageContaining("currency");
    }

    @Test
    void read_shouldThrowUnprocessable_whenQuantityIsNotDecimal() {
        var json = order(SOURCE_ORDER_ID_FIELD, "KZT", line("-2", "10.00"));

        assertThatThrownBy(() -> PayloadReading.read(json, OrderAcceptedPayload.class))
                .isInstanceOf(UnprocessableEventException.class)
                .hasMessageContaining("quantity");
    }

    @Test
    void read_shouldThrowUnprocessable_whenUnitPriceIsMissing() {
        var json = order(SOURCE_ORDER_ID_FIELD, "KZT", "{\"quantity\":\"1\"}");

        assertThatThrownBy(() -> PayloadReading.read(json, OrderAcceptedPayload.class))
                .isInstanceOf(UnprocessableEventException.class)
                .hasMessageContaining("unitPrice");
    }

    private static String order(String sourceOrderIdField, String currency, String lines) {
        return "{\"orderId\":\"%s\",%s\"clientId\":\"%s\",\"currency\":\"%s\",\"lines\":[%s]}"
                .formatted(ORDER_ID, sourceOrderIdField, CLIENT_ID, currency, lines);
    }

    private static String line(String quantity, String unitPrice) {
        return ("{\"productId\":\"%s\",\"unitName\":\"box\",\"coefficient\":\"12\",\"quantity\":\"%s\","
                + "\"unitPrice\":\"%s\"}").formatted(UUID.randomUUID(), quantity, unitPrice);
    }
}
