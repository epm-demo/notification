package com.platform.notification.service.payload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.platform.notification.event.UnprocessableEventException;
import com.platform.notification.support.PayloadReading;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class OrderRejectedPayloadTest {

    private static final UUID ORDER_ID = UUID.fromString("e4f7c2a9-1b3d-4e6f-8a0c-5d9b2f7e1c34");
    private static final UUID CLIENT_ID = UUID.fromString("5d2b7e64-0c1f-4a8e-b3f9-7a6c2e9d1b40");
    private static final String SOURCE_ORDER_ID = "SF-2026-000318";

    @Test
    void read_shouldExposeOrderIdAndReason_whenBothPresent() {
        var payload = read("\"%s\"".formatted(ORDER_ID), "\"Unknown product\"");

        assertThat(payload.orderId()).contains(ORDER_ID);
        assertThat(payload.sourceOrderId()).isEqualTo(SOURCE_ORDER_ID);
        assertThat(payload.clientId()).isEqualTo(CLIENT_ID);
        assertThat(payload.reason()).contains("Unknown product");
    }

    @Test
    void read_shouldReturnEmptyOrderIdAndReason_whenBothNull() {
        var payload = read("null", "null");

        assertThat(payload.orderId()).isEmpty();
        assertThat(payload.reason()).isEmpty();
    }

    @Test
    void reason_shouldBeEmpty_whenReasonIsBlank() {
        var payload = read("null", "\"  \"");

        assertThat(payload.reason()).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("invalidBodies")
    void read_shouldThrowUnprocessable_whenRequiredFieldIsInvalid(String json) {
        assertThatThrownBy(() -> PayloadReading.read(json, OrderRejectedPayload.class))
                .isInstanceOf(UnprocessableEventException.class);
    }

    private static Stream<Named<String>> invalidBodies() {
        return Stream.of(
                Named.of("blank sourceOrderId", """
                        {"orderId":null,"sourceOrderId":" ","clientId":"%s","reason":null}""".formatted(CLIENT_ID)),
                Named.of("clientId missing", """
                        {"orderId":null,"sourceOrderId":"%s","reason":null}""".formatted(SOURCE_ORDER_ID)));
    }

    private static OrderRejectedPayload read(String orderIdJson, String reasonJson) {
        var json = """
                {"orderId":%s,"sourceOrderId":"%s","clientId":"%s","reason":%s}"""
                .formatted(orderIdJson, SOURCE_ORDER_ID, CLIENT_ID, reasonJson);
        return PayloadReading.read(json, OrderRejectedPayload.class);
    }
}
