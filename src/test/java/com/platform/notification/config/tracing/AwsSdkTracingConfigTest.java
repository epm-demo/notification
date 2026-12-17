package com.platform.notification.config.tracing;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.tracing.ParentSpanOnlyInterceptor;
import io.opentelemetry.api.OpenTelemetry;
import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.core.interceptor.ExecutionInterceptor;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

class AwsSdkTracingConfigTest {

    private static final URI LOCAL_ENDPOINT = URI.create("http://localhost:4566");
    private static final Region REGION = Region.EU_CENTRAL_1;
    private static final Duration CALL_TIMEOUT = Duration.ofSeconds(4);

    private final AwsSdkTracingConfig config = new AwsSdkTracingConfig();
    private final ParentSpanOnlyInterceptor interceptor = config.awsSdkTracingInterceptor(OpenTelemetry.noop());

    @Test
    void dynamoDbClientTracing_shouldRegisterGivenInterceptor_whenCustomizingClient() {
        var builder = DynamoDbClient.builder();

        config.dynamoDbClientTracing(interceptor).customize(builder);

        assertThat(builder.overrideConfiguration().executionInterceptors()).containsExactly(interceptor);
    }

    @Test
    void dynamoDbClientTracing_shouldKeepExistingInterceptorsAndTimeouts_whenCustomizingClient() {
        ExecutionInterceptor existing = new ExecutionInterceptor() {};
        var builder = DynamoDbClient.builder()
                .overrideConfiguration(ClientOverrideConfiguration.builder()
                        .addExecutionInterceptor(existing)
                        .apiCallTimeout(CALL_TIMEOUT)
                        .build());

        config.dynamoDbClientTracing(interceptor).customize(builder);

        var overrides = builder.overrideConfiguration();
        assertThat(overrides.executionInterceptors()).containsExactly(existing, interceptor);
        assertThat(overrides.apiCallTimeout()).contains(CALL_TIMEOUT);
    }

    @Test
    void dynamoDbClientTracing_shouldKeepLocalEndpointAndRegion_whenClientIsBuilt() {
        var builder = DynamoDbClient.builder()
                .endpointOverride(LOCAL_ENDPOINT)
                .region(REGION)
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")));

        config.dynamoDbClientTracing(interceptor).customize(builder);

        try (var client = builder.build()) {
            var configuration = client.serviceClientConfiguration();
            assertThat(configuration.endpointOverride()).contains(LOCAL_ENDPOINT);
            assertThat(configuration.region()).isEqualTo(REGION);
            assertThat(configuration.overrideConfiguration().executionInterceptors()).contains(interceptor);
        }
    }
}
