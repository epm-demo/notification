package com.platform.notification.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.platform.notification.support.EventMessages;
import com.platform.notification.support.IntegrationTest;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@AutoConfigureTracing
@ExtendWith(OutputCaptureExtension.class)
class EventQueueTracingIT extends IntegrationTest {

    private static final String TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";
    private static final String TRACEPARENT = "00-" + TRACE_ID + "-00f067aa0ba902b7-01";
    private static final Pattern TRACE_ID_FIELD = Pattern.compile("\"traceId\":\"([0-9a-f]{32})\"");

    @Test
    void onMessage_shouldLogIncomingTraceId_whenTraceparentPresent(CapturedOutput output) {
        var clientId = registerRecipient();

        publishOrderAccepted(clientId, Map.of("traceparent", TRACEPARENT));

        var lines = awaitLogLinesFor(output, clientId);
        assertThat(lines).isNotEmpty().allSatisfy(line -> assertThat(line).contains(TRACE_ID));
    }

    @Test
    void onMessage_shouldUseNewTraceId_whenNextMessageHasNoTraceparent(CapturedOutput output) {
        var tracedClientId = registerRecipient();
        publishOrderAccepted(tracedClientId, Map.of("traceparent", TRACEPARENT));
        awaitLogLinesFor(output, tracedClientId);
        var untracedClientId = registerRecipient();

        publishOrderAccepted(untracedClientId, Map.of());

        var lines = awaitLogLinesFor(output, untracedClientId);
        assertThat(lines).isNotEmpty().allSatisfy(line -> {
            assertThat(line).doesNotContain(TRACE_ID);
            assertThat(TRACE_ID_FIELD.matcher(line).find()).isTrue();
        });
    }

    private String registerRecipient() {
        var clientId = UUID.randomUUID().toString();
        putEmailRecipient(clientId, EventMessages.uniqueAddress(clientId));
        return clientId;
    }

    private void publishOrderAccepted(String clientId, Map<String, String> attributes) {
        var sourceOrderId = UUID.randomUUID().toString();
        bus.publish("OrderAccepted", EventMessages.envelope("OrderAccepted", """
                {"orderId":"e4f7c2a9-1b3d-4e6f-8a0c-5d9b2f7e1c34","sourceOrderId":"%s","clientId":"%s","lines":[\
                {"productId":"3c8a1f52-7d4e-4b19-a6c2-8e0f5d3b7a91","unitName":"box","coefficient":"12",\
                "quantity":"2","unitPrice":"10200.00"}]}""".formatted(sourceOrderId, clientId)), attributes);
    }

    private List<String> awaitLogLinesFor(CapturedOutput output, String clientId) {
        return await().atMost(DELIVERY_TIMEOUT)
                .pollInterval(POLL_INTERVAL)
                .until(() -> output.getAll().lines().filter(line -> line.contains(clientId)).toList(),
                        lines -> !lines.isEmpty());
    }
}
