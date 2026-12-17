package com.platform.notification.config.email;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.support.EmailFixtures;
import com.platform.notification.tracing.ParentSpanOnlyInterceptor;
import java.net.URI;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.interceptor.ExecutionInterceptor;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sesv2.SesV2Client;

class SesClientConfigTest {

    private static final String LOCAL_ENDPOINT = "http://localhost:4566";
    private static final Region REGION = Region.EU_CENTRAL_1;

    private final ParentSpanOnlyInterceptor interceptor = new ParentSpanOnlyInterceptor(new ExecutionInterceptor() {});

    @Test
    void sesClient_shouldRegisterTracingInterceptor_whenBuilt() {
        try (var client = sesClient(LOCAL_ENDPOINT)) {
            assertThat(client.serviceClientConfiguration().overrideConfiguration().executionInterceptors())
                    .contains(interceptor);
        }
    }

    @Test
    void sesClient_shouldKeepTimeoutsAndSingleAttempt_whenTracingInterceptorRegistered() {
        var properties = EmailFixtures.properties(LOCAL_ENDPOINT);

        try (var client = new SesClientConfig().sesClient(properties, () -> REGION, credentials(), interceptor)) {
            var overrides = client.serviceClientConfiguration().overrideConfiguration();
            assertThat(overrides.apiCallTimeout()).contains(properties.apiCallTimeout());
            assertThat(overrides.apiCallAttemptTimeout()).contains(properties.apiCallAttemptTimeout());
            assertThat(overrides.retryStrategy()).hasValueSatisfying(
                    strategy -> assertThat(strategy.maxAttempts()).isEqualTo(1));
        }
    }

    @Test
    void sesClient_shouldUseProvidedRegion_whenBuilt() {
        try (var client = sesClient(LOCAL_ENDPOINT)) {
            assertThat(client.serviceClientConfiguration().region()).isEqualTo(REGION);
        }
    }

    @Test
    void sesClient_shouldOverrideEndpoint_whenEndpointIsSet() {
        try (var client = sesClient(LOCAL_ENDPOINT)) {
            assertThat(client.serviceClientConfiguration().endpointOverride()).contains(URI.create(LOCAL_ENDPOINT));
        }
    }

    @Test
    void sesClient_shouldUseDefaultEndpoint_whenEndpointIsBlank() {
        try (var client = sesClient("")) {
            assertThat(client.serviceClientConfiguration().endpointOverride()).isEmpty();
        }
    }

    private SesV2Client sesClient(String endpoint) {
        return new SesClientConfig().sesClient(EmailFixtures.properties(endpoint), () -> REGION, credentials(),
                interceptor);
    }

    private static StaticCredentialsProvider credentials() {
        return StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test"));
    }
}
