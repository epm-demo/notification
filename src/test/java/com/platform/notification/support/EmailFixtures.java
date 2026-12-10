package com.platform.notification.support;

import com.platform.notification.config.email.EmailProperties;
import com.platform.notification.config.email.EmailProperties.CircuitBreakerSettings;
import com.platform.notification.config.email.EmailProperties.RetrySettings;
import java.time.Duration;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.sesv2.model.InternalServiceErrorException;
import software.amazon.awssdk.services.sesv2.model.MessageRejectedException;
import software.amazon.awssdk.services.sesv2.model.SesV2Exception;
import software.amazon.awssdk.services.sesv2.model.TooManyRequestsException;

public final class EmailFixtures {

    public static final String SENDER = "no-reply@notification.example.com";
    public static final String ADDRESS = "jane.doe@example.com";
    public static final int MAX_ATTEMPTS = 3;
    private static final int MINIMUM_CALLS = 5;
    public static final int SLIDING_WINDOW = 10;

    private static final float FAILURE_RATE_THRESHOLD = 50;
    private static final int HALF_OPEN_CALLS = 1;
    private static final Duration TINY_WAIT = Duration.ofMillis(1);
    private static final Duration LONG_WAIT = Duration.ofMinutes(1);
    private static final String FAILURE_MESSAGE = "Cannot deliver to " + ADDRESS;

    private EmailFixtures() {}

    public static EmailProperties properties(String endpoint) {
        return properties(endpoint, MINIMUM_CALLS);
    }

    public static EmailProperties properties(String endpoint, int minimumCalls) {
        return new EmailProperties(
                SENDER,
                endpoint,
                Duration.ofSeconds(5),
                Duration.ofSeconds(3),
                new RetrySettings(MAX_ATTEMPTS, TINY_WAIT),
                new CircuitBreakerSettings(
                        FAILURE_RATE_THRESHOLD, SLIDING_WINDOW, minimumCalls, LONG_WAIT, HALF_OPEN_CALLS));
    }

    public static SesV2Exception serverError(String requestId) {
        return (SesV2Exception) InternalServiceErrorException.builder()
                .message(FAILURE_MESSAGE)
                .statusCode(500)
                .requestId(requestId)
                .build();
    }

    public static SesV2Exception throttled(String requestId) {
        return (SesV2Exception) TooManyRequestsException.builder()
                .message(FAILURE_MESSAGE)
                .statusCode(429)
                .requestId(requestId)
                .build();
    }

    public static SesV2Exception rejected(String requestId) {
        return (SesV2Exception) MessageRejectedException.builder()
                .message(FAILURE_MESSAGE)
                .statusCode(400)
                .requestId(requestId)
                .build();
    }

    public static SdkClientException clientFailure() {
        return SdkClientException.create("Unable to execute HTTP request: connect timed out");
    }
}
