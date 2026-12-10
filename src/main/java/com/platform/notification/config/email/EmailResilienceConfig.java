package com.platform.notification.config.email;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import java.util.function.Predicate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.exception.SdkServiceException;

@Configuration
public class EmailResilienceConfig {

    private static final String EMAIL = "email";
    private static final int FIRST_SERVER_ERROR_STATUS = 500;

    @Bean
    public Retry emailRetry(EmailProperties properties) {
        var settings = properties.retry();
        var config = RetryConfig.custom()
                .maxAttempts(settings.maxAttempts())
                .waitDuration(settings.waitDuration())
                .retryOnException(EmailResilienceConfig::isTransientFailure)
                .ignoreExceptions(CallNotPermittedException.class)
                .build();
        return Retry.of(EMAIL, config);
    }

    @Bean
    public CircuitBreaker emailCircuitBreaker(EmailProperties properties) {
        var settings = properties.circuitBreaker();
        var config = CircuitBreakerConfig.custom()
                .failureRateThreshold(settings.failureRateThreshold())
                .slidingWindowSize(settings.slidingWindowSize())
                .minimumNumberOfCalls(settings.minimumNumberOfCalls())
                .waitDurationInOpenState(settings.waitInOpenState())
                .permittedNumberOfCallsInHalfOpenState(settings.permittedCallsInHalfOpenState())
                .ignoreException(Predicate.not(EmailResilienceConfig::isTransientFailure))
                .build();
        return CircuitBreaker.of(EMAIL, config);
    }

    static boolean isTransientFailure(Throwable failure) {
        return switch (failure) {
            case SdkClientException clientFailure -> true;
            case SdkServiceException serviceFailure -> serviceFailure.statusCode() >= FIRST_SERVER_ERROR_STATUS
                    || serviceFailure.isThrottlingException();
            default -> false;
        };
    }
}
