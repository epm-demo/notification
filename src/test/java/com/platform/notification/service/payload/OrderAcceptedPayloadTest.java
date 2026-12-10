package com.platform.notification.service.payload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.platform.notification.event.UnprocessableEventException;
import com.platform.notification.support.PayloadReading;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class OrderAcceptedPayloadTest {

    private static final UUID ORDER_ID = UUID.fromString("e4f7c2a9-1b3d-4e6f-8a0c-5d9b2f7e1c34");
    private static final UUID CLIENT_ID = UUID.fromString("5d2b7e64-0c1f-4a8e-b3f9-7a6c2e9d1b40");
    private static final UUID PRODUCT_ID = UUID.fromString("3c8a1f52-7d4e-4b19-a6c2-8e0f5d3b7a91");
    private static final String VALID_LINE = """
            {"productId": "%s", "unitName": "box", "coefficient": "12", "quantity": "2", "unitPrice": "10.00"}"""
            .formatted(PRODUCT_ID);
    private static final String VALID_PAYLOAD = """
            {
              "orderId": "%s",
              "sourceOrderId": "SF-2026-000318",
              "clientId": "%s",
              "currency": "KZT",
              "lines": [%s]
            }
            """.formatted(ORDER_ID, CLIENT_ID, VALID_LINE);
    private static final OrderAcceptedPayload EXPECTED = new OrderAcceptedPayload(
            ORDER_ID, CLIENT_ID, "KZT", List.of(new OrderLinePayload("2", "10.00")));

    @Test
    void read_shouldReturnPayload_whenPayloadMatchesContract() {
        var payload = PayloadReading.read(VALID_PAYLOAD, OrderAcceptedPayload.class);

        assertThat(payload).isEqualTo(EXPECTED);
    }

    @Test
    void totalAmount_shouldSumQuantityTimesUnitPrice_whenOrderHasLines() {
        var secondLine = """
                {"quantity": "1.5", "unitPrice": "100.00"}""";
        var json = VALID_PAYLOAD.replace(VALID_LINE, VALID_LINE + "," + secondLine);

        var payload = PayloadReading.read(json, OrderAcceptedPayload.class);

        assertThat(payload.totalAmount()).isEqualByComparingTo(new BigDecimal("170.00"));
    }

    @ParameterizedTest
    @MethodSource("bodiesWithUnusedFieldsBroken")
    void read_shouldAccept_whenFieldsNotificationDoesNotUseAreMalformedOrMissing(String json) {
        var payload = PayloadReading.read(json, OrderAcceptedPayload.class);

        assertThat(payload).isEqualTo(EXPECTED);
    }

    @ParameterizedTest
    @MethodSource("invalidBodies")
    void read_shouldThrowUnprocessable_whenUsedFieldIsInvalid(String json) {
        assertThatThrownBy(() -> PayloadReading.read(json, OrderAcceptedPayload.class))
                .isInstanceOf(UnprocessableEventException.class);
    }

    private static Stream<Named<String>> bodiesWithUnusedFieldsBroken() {
        return Stream.of(
                Named.of("malformed line fields", VALID_PAYLOAD
                        .replace("\"" + PRODUCT_ID + "\"", "\"not-a-uuid\"")
                        .replace("\"box\"", "\"\"")
                        .replace("\"12\"", "\"twelve\"")),
                Named.of("missing line fields and sourceOrderId", VALID_PAYLOAD
                        .replace(VALID_LINE, """
                                {"quantity": "2", "unitPrice": "10.00"}""")
                        .replace("\"sourceOrderId\": \"SF-2026-000318\",", "")),
                Named.of("malformed sourceOrderId", VALID_PAYLOAD
                        .replace("\"SF-2026-000318\"", "{\"unexpected\": true}")));
    }

    private static Stream<Named<String>> invalidBodies() {
        return Stream.of(
                Named.of("empty lines", VALID_PAYLOAD.replace(VALID_LINE, "")),
                Named.of("currency not an ISO code", VALID_PAYLOAD.replace("\"KZT\"", "\"tenge\"")),
                Named.of("negative quantity", VALID_PAYLOAD.replace("\"quantity\": \"2\"", "\"quantity\": \"-2\"")),
                Named.of("unit price missing", VALID_PAYLOAD.replace(", \"unitPrice\": \"10.00\"", "")));
    }
}
