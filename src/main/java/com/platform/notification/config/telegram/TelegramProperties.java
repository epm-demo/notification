package com.platform.notification.config.telegram;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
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
@ConfigurationProperties("notification.telegram")
public record TelegramProperties(
        @NotBlank String secretId,
        @NotNull String secretsEndpoint,
        @NotNull URI apiBaseUrl,
        @NotNull Duration tokenRefresh,
        @NotNull Duration pollTimeout,
        @NotNull Duration requestTimeout,
        @NotNull @Valid CircuitBreakerSettings circuitBreaker) {

    public Optional<URI> secretsEndpointOverride() {
        return StringUtils.hasText(secretsEndpoint) ? Optional.of(URI.create(secretsEndpoint)) : Optional.empty();
    }

    @AssertTrue(message = "token-refresh, poll-timeout and request-timeout must be positive")
    public boolean isEveryDurationPositive() {
        return tokenRefresh != null && tokenRefresh.isPositive()
                && pollTimeout != null && pollTimeout.isPositive()
                && requestTimeout != null && requestTimeout.isPositive();
    }

    public record CircuitBreakerSettings(
            @Positive @Max(100) float failureRateThreshold,
            @Positive int slidingWindowSize,
            @Positive int minimumNumberOfCalls,
            @NotNull Duration waitInOpenState,
            @Positive int permittedCallsInHalfOpenState) {}
}
