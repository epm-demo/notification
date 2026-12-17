package com.platform.notification.config.email;

import com.platform.notification.tracing.ParentSpanOnlyInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.regions.providers.AwsRegionProvider;
import software.amazon.awssdk.services.sesv2.SesV2Client;

@Configuration
public class SesClientConfig {

    private static final int SINGLE_ATTEMPT = 1;

    @Bean
    public SesV2Client sesClient(
            EmailProperties properties,
            AwsRegionProvider regionProvider,
            AwsCredentialsProvider credentialsProvider,
            ParentSpanOnlyInterceptor awsSdkTracingInterceptor) {
        var builder = SesV2Client.builder()
                .region(regionProvider.getRegion())
                .credentialsProvider(credentialsProvider)
                .overrideConfiguration(timeoutsWithoutRetries(properties).toBuilder()
                        .addExecutionInterceptor(awsSdkTracingInterceptor)
                        .build());
        properties.endpointOverride().ifPresent(builder::endpointOverride);
        return builder.build();
    }

    private static ClientOverrideConfiguration timeoutsWithoutRetries(EmailProperties properties) {
        return ClientOverrideConfiguration.builder()
                .apiCallTimeout(properties.apiCallTimeout())
                .apiCallAttemptTimeout(properties.apiCallAttemptTimeout())
                .retryStrategy(strategy -> strategy.maxAttempts(SINGLE_ATTEMPT))
                .build();
    }
}
