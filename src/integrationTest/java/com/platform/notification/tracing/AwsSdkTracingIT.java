package com.platform.notification.tracing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;

import com.platform.notification.support.AwsFixture;
import com.platform.notification.support.CapturedSpans;
import com.platform.notification.support.EventMessages;
import com.platform.notification.support.IntegrationTest;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.sdk.trace.data.SpanData;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.context.annotation.Import;

@AutoConfigureTracing
@Import(CapturedSpans.class)
class AwsSdkTracingIT extends IntegrationTest {

    private static final String HANDLER_SPAN = "notification receive";
    private static final String AWS_API = "aws-api";
    private static final AttributeKey<String> RPC_SYSTEM = AttributeKey.stringKey("rpc.system");
    private static final AttributeKey<String> RPC_SERVICE = AttributeKey.stringKey("rpc.service");
    private static final AttributeKey<String> RPC_METHOD = AttributeKey.stringKey("rpc.method");
    private static final AttributeKey<List<String>> TABLE_NAMES = AttributeKey.stringArrayKey(
            "aws.dynamodb.table_names");

    @Autowired
    private CapturedSpans spans;

    private String clientId;
    private String address;
    private String sourceOrderId;
    private UUID eventId;

    @BeforeEach
    void setUp() {
        clientId = UUID.randomUUID().toString();
        address = EventMessages.uniqueAddress(clientId);
        sourceOrderId = UUID.randomUUID().toString();
        eventId = UUID.randomUUID();
        putEmailRecipient(clientId, address);
        spans.clear();
    }

    @Test
    void orderAccepted_shouldExportDynamoDbSpansWithTableAndOperationUnderHandlerSpan_whenEventHandled() {
        publishOrderAccepted();

        var handler = awaitHandlerSpan();

        assertThat(spansOf("DynamoDb"))
                .allSatisfy(span -> assertChildOf(span, handler))
                .extracting(span -> span.getAttributes().get(RPC_METHOD), span -> span.getAttributes().get(TABLE_NAMES))
                .contains(
                        tuple("GetItem", List.of(AwsFixture.RECIPIENTS_TABLE)),
                        tuple("PutItem", List.of(AwsFixture.INBOX_TABLE)));
    }

    @Test
    void orderAccepted_shouldExportSesSendEmailSpanUnderHandlerSpan_whenEventHandled() {
        publishOrderAccepted();

        var handler = awaitHandlerSpan();

        assertThat(spansOf("SesV2")).singleElement().satisfies(span -> {
            assertChildOf(span, handler);
            assertThat(span.getAttributes().get(RPC_METHOD)).isEqualTo("SendEmail");
        });
    }

    @Test
    void orderAccepted_shouldRecordNoItemOrMessageValuesOnAwsSdkSpans_whenEventHandled() {
        publishOrderAccepted();

        awaitHandlerSpan();

        assertThat(awsSdkSpans()).isNotEmpty()
                .flatExtracting(span -> span.getAttributes().asMap().values())
                .map(String::valueOf)
                .noneMatch(value -> value.contains(clientId) || value.contains(address)
                        || value.contains(sourceOrderId) || value.contains(eventId.toString()));
    }

    @Test
    void orderAccepted_shouldExportNoRootAwsSdkSpan_whenEventHandled() {
        publishOrderAccepted();

        awaitHandlerSpan();

        assertThat(awsSdkSpans()).isNotEmpty()
                .allSatisfy(span -> assertThat(span.getParentSpanContext().isValid()).isTrue());
    }

    private void publishOrderAccepted() {
        bus.publish("OrderAccepted", EventMessages.envelope(eventId, "OrderAccepted",
                EventMessages.orderAcceptedPayload(sourceOrderId, clientId)));
    }

    private SpanData awaitHandlerSpan() {
        awaitEmailTo(address);
        return await().atMost(DELIVERY_TIMEOUT)
                .pollInterval(POLL_INTERVAL)
                .until(this::handlerSpanWithEmail, Objects::nonNull);
    }

    private SpanData handlerSpanWithEmail() {
        var emailTraces = spansOf("SesV2").stream().map(SpanData::getTraceId).toList();
        return spans.finished()
                .stream()
                .filter(span -> span.getName().equals(HANDLER_SPAN))
                .filter(span -> emailTraces.contains(span.getTraceId()))
                .findFirst()
                .orElse(null);
    }

    private static void assertChildOf(SpanData span, SpanData handler) {
        assertThat(span.getKind()).isEqualTo(SpanKind.CLIENT);
        assertThat(span.getTraceId()).isEqualTo(handler.getTraceId());
        assertThat(span.getParentSpanId()).isEqualTo(handler.getSpanId());
    }

    private List<SpanData> spansOf(String service) {
        return awsSdkSpans().stream().filter(span -> service.equals(span.getAttributes().get(RPC_SERVICE))).toList();
    }

    private List<SpanData> awsSdkSpans() {
        return spans.finished()
                .stream()
                .filter(span -> AWS_API.equals(span.getAttributes().get(RPC_SYSTEM)))
                .toList();
    }
}
