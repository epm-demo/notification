package com.platform.notification.config.tracing;

import com.platform.notification.tracing.ParentSpanOnlyInterceptor;
import io.awspring.cloud.autoconfigure.dynamodb.DynamoDbClientCustomizer;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.instrumentation.awssdk.v2_2.AwsSdkTelemetry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AwsSdkTracingConfig {

    @Bean
    public ParentSpanOnlyInterceptor awsSdkTracingInterceptor(OpenTelemetry openTelemetry) {
        return new ParentSpanOnlyInterceptor(AwsSdkTelemetry.create(openTelemetry).createExecutionInterceptor());
    }

    @Bean
    public DynamoDbClientCustomizer dynamoDbClientTracing(ParentSpanOnlyInterceptor awsSdkTracingInterceptor) {
        return builder -> builder.overrideConfiguration(builder.overrideConfiguration()
                .toBuilder()
                .addExecutionInterceptor(awsSdkTracingInterceptor)
                .build());
    }
}
