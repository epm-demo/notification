package com.platform.notification.tracing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.platform.notification.config.email.SesClientConfig;
import com.platform.notification.config.tracing.AwsSdkTracingConfig;
import com.platform.notification.support.EmailFixtures;
import com.platform.notification.support.FakeAwsEndpoint;
import com.platform.notification.support.RecordedSpans;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.sdk.trace.data.SpanData;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ResourceNotFoundException;
import software.amazon.awssdk.services.sesv2.SesV2Client;

class ParentSpanOnlyInterceptorAwsSdkTest {

    private static final String TABLE = "notification-recipients";
    private static final String KEY_VALUE = "client-7f3a91";
    private static final String ITEM_VALUE = "buyer@example.com";
    private static final AttributeKey<List<String>> TABLE_NAMES = AttributeKey.stringArrayKey(
            "aws.dynamodb.table_names");
    private static final AttributeKey<String> RPC_METHOD = AttributeKey.stringKey("rpc.method");
    private static final String XRAY_TRACE_HEADER = "X-Amzn-Trace-Id";
    private static final String SES_SENT = "{\"MessageId\":\"0100018c-msg\"}";
    private static final String NOT_FOUND_BODY = """
            {"__type":"com.amazonaws.dynamodb.v20120810#ResourceNotFoundException",\
            "message":"Requested resource not found"}""";

    private static final StaticCredentialsProvider CREDENTIALS = StaticCredentialsProvider.create(
            AwsBasicCredentials.create("test", "test"));
    private static final String SUBJECT = "Order 7f3a91 accepted";
    private static final String BODY = "Your order of 2 boxes is accepted.";

    private final RecordedSpans spans = new RecordedSpans();

    private FakeAwsEndpoint endpoint;
    private DynamoDbClient client;
    private SesV2Client sesClient;

    @BeforeEach
    void setUp() throws IOException {
        endpoint = new FakeAwsEndpoint();
        var builder = DynamoDbClient.builder()
                .endpointOverride(endpoint.uri())
                .region(Region.US_EAST_1)
                .credentialsProvider(CREDENTIALS)
                .overrideConfiguration(config -> config.retryStrategy(retry -> retry.maxAttempts(1)));
        var tracing = new AwsSdkTracingConfig();
        var interceptor = tracing.awsSdkTracingInterceptor(spans.openTelemetry());
        tracing.dynamoDbClientTracing(interceptor).customize(builder);
        client = builder.build();
        sesClient = new SesClientConfig().sesClient(EmailFixtures.properties(endpoint.uri().toString()),
                () -> Region.US_EAST_1, CREDENTIALS, interceptor);
    }

    @AfterEach
    void tearDown() {
        client.close();
        sesClient.close();
        endpoint.close();
    }

    @Test
    void getItem_shouldExportNoSpan_whenNoParentSpanIsCurrent() {
        getItem();

        assertThat(spans.finished()).isEmpty();
    }

    @Test
    void getItem_shouldSendNoXrayTraceHeader_whenNoParentSpanIsCurrent() {
        getItem();

        assertThat(endpoint.receivedHeaders()).singleElement()
                .satisfies(headers -> assertThat(headers.containsKey(XRAY_TRACE_HEADER)).isFalse());
    }

    @Test
    void getItem_shouldExportClientSpanWithTableAndOperationUnderParent_whenParentSpanIsCurrent() {
        var parent = spans.startParent();
        try (var ignored = parent.makeCurrent()) {
            getItem();
        } finally {
            parent.end();
        }

        assertThat(sdkSpans()).singleElement().satisfies(span -> {
            assertThat(span.getKind()).isEqualTo(SpanKind.CLIENT);
            assertThat(span.getParentSpanId()).isEqualTo(parent.getSpanContext().getSpanId());
            assertThat(span.getAttributes().get(TABLE_NAMES)).containsExactly(TABLE);
            assertThat(span.getAttributes().get(RPC_METHOD)).isEqualTo("GetItem");
        });
    }

    @Test
    void getItem_shouldSendXrayTraceHeaderOfParentTrace_whenParentSpanIsCurrent() {
        var parent = spans.startParent();
        try (var ignored = parent.makeCurrent()) {
            getItem();
        } finally {
            parent.end();
        }

        assertThat(endpoint.receivedHeaders()).singleElement()
                .satisfies(headers -> assertThat(headers.getFirst(XRAY_TRACE_HEADER))
                        .contains(parent.getSpanContext().getTraceId().substring(8)));
    }

    @Test
    void putItem_shouldRecordNoItemValuesOnSpan_whenParentSpanIsCurrent() {
        var parent = spans.startParent();
        try (var ignored = parent.makeCurrent()) {
            client.putItem(request -> request.tableName(TABLE)
                    .item(Map.of("clientId", AttributeValue.fromS(KEY_VALUE), "email",
                            AttributeValue.fromS(ITEM_VALUE))));
        } finally {
            parent.end();
        }

        assertThat(sdkSpans()).singleElement().satisfies(span -> {
            assertThat(span.getAttributes().get(RPC_METHOD)).isEqualTo("PutItem");
            assertThat(span.getAttributes().asMap().values()).map(String::valueOf)
                    .noneMatch(value -> value.contains(KEY_VALUE) || value.contains(ITEM_VALUE));
        });
    }

    @Test
    void getItem_shouldThrowServiceErrorAndExportNoSpan_whenServiceFailsWithoutParentSpan() {
        endpoint.answerWith(400, NOT_FOUND_BODY);

        assertThatThrownBy(this::getItem).isInstanceOf(ResourceNotFoundException.class);

        assertThat(spans.finished()).isEmpty();
    }

    @Test
    void getItem_shouldExportErrorSpanUnderParent_whenServiceFailsUnderParentSpan() {
        endpoint.answerWith(400, NOT_FOUND_BODY);
        var parent = spans.startParent();
        try (var ignored = parent.makeCurrent()) {
            assertThatThrownBy(this::getItem).isInstanceOf(ResourceNotFoundException.class);
        } finally {
            parent.end();
        }

        assertThat(sdkSpans()).singleElement().satisfies(span -> {
            assertThat(span.getParentSpanId()).isEqualTo(parent.getSpanContext().getSpanId());
            assertThat(span.getStatus().getStatusCode()).isEqualTo(StatusCode.ERROR);
        });
    }

    @Test
    void sendEmail_shouldExportNoSpan_whenNoParentSpanIsCurrent() {
        endpoint.answerWith(200, SES_SENT);

        sendEmail();

        assertThat(spans.finished()).isEmpty();
    }

    @Test
    void sendEmail_shouldExportClientSpanWithOperationUnderParent_whenParentSpanIsCurrent() {
        endpoint.answerWith(200, SES_SENT);
        var parent = spans.startParent();
        try (var ignored = parent.makeCurrent()) {
            sendEmail();
        } finally {
            parent.end();
        }

        assertThat(sdkSpans()).singleElement().satisfies(span -> {
            assertThat(span.getKind()).isEqualTo(SpanKind.CLIENT);
            assertThat(span.getParentSpanId()).isEqualTo(parent.getSpanContext().getSpanId());
            assertThat(span.getAttributes().get(RPC_METHOD)).isEqualTo("SendEmail");
        });
    }

    @Test
    void sendEmail_shouldRecordNoAddressOrContentOnSpan_whenParentSpanIsCurrent() {
        endpoint.answerWith(200, SES_SENT);
        var parent = spans.startParent();
        try (var ignored = parent.makeCurrent()) {
            sendEmail();
        } finally {
            parent.end();
        }

        assertThat(sdkSpans()).singleElement()
                .satisfies(span -> assertThat(span.getAttributes().asMap().values()).map(String::valueOf)
                        .noneMatch(value -> value.contains(EmailFixtures.ADDRESS)
                                || value.contains(EmailFixtures.SENDER) || value.contains(SUBJECT)
                                || value.contains(BODY)));
    }

    private void sendEmail() {
        sesClient.sendEmail(request -> request.fromEmailAddress(EmailFixtures.SENDER)
                .destination(destination -> destination.toAddresses(EmailFixtures.ADDRESS))
                .content(content -> content.simple(message -> message
                        .subject(subject -> subject.data(SUBJECT))
                        .body(body -> body.text(text -> text.data(BODY))))));
    }

    private void getItem() {
        client.getItem(request -> request.tableName(TABLE).key(Map.of("clientId", AttributeValue.fromS(KEY_VALUE))));
    }

    private List<SpanData> sdkSpans() {
        return spans.finished().stream().filter(span -> !span.getName().equals("parent")).toList();
    }
}
