package com.platform.notification.config.email;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.net.URI;
import java.time.Duration;
import java.util.Optional;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("notification.email")
public record EmailProperties(
        @NotBlank @Email String sender,
        @NotNull String endpoint,
        @NotNull Duration apiCallTimeout,
        @NotNull Duration apiCallAttemptTimeout,
        @NotNull @Valid RetrySettings retry,
        @NotNull @Valid CircuitBreakerSettings circuitBreaker) {

    public Optional<URI> endpointOverride() {
        return StringUtils.hasText(endpoint) ? Optional.of(URI.create(endpoint)) : Optional.empty();
    }

    public record RetrySettings(
            @Positive int maxAttempts,
            @NotNull Duration waitDuration) {}

    public record CircuitBreakerSettings(
            @Positive @Max(100) float failureRateThreshold,
            @Positive int slidingWindowSize,
            @Positive int minimumNumberOfCalls,
            @NotNull Duration waitInOpenState,
            @Positive int permittedCallsInHalfOpenState) {}
}
