package com.platform.notification.config.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.platform.notification.support.EmailFixtures;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class EmailResilienceConfigTest {

    private final EmailResilienceConfig config = new EmailResilienceConfig();
    private final EmailProperties properties = EmailFixtures.properties("");
    private final Retry retry = config.emailRetry(properties);
    private final CircuitBreaker circuitBreaker = config.emailCircuitBreaker(properties);

    @Test
    void emailRetry_shouldRetryUpToMaxAttempts_whenSesReturnsServerError() {
        assertThat(attemptsUntilGivingUp(EmailFixtures.serverError("request-1")))
                .isEqualTo(EmailFixtures.MAX_ATTEMPTS);
    }

    @Test
    void emailRetry_shouldRetryUpToMaxAttempts_whenSesThrottles() {
        assertThat(attemptsUntilGivingUp(EmailFixtures.throttled("request-1"))).isEqualTo(EmailFixtures.MAX_ATTEMPTS);
    }

    @Test
    void emailRetry_shouldRetryUpToMaxAttempts_whenClientFails() {
        assertThat(attemptsUntilGivingUp(EmailFixtures.clientFailure())).isEqualTo(EmailFixtures.MAX_ATTEMPTS);
    }

    @Test
    void emailRetry_shouldTryOnce_whenSesRejectsPermanently() {
        assertThat(attemptsUntilGivingUp(EmailFixtures.rejected("request-1"))).isEqualTo(1);
    }

    @Test
    void emailRetry_shouldTryOnce_whenCircuitRejectsCall() {
        var rejectedByCircuit = CallNotPermittedException.createCallNotPermittedException(circuitBreaker);

        assertThat(attemptsUntilGivingUp(rejectedByCircuit)).isEqualTo(1);
    }

    @Test
    void emailRetry_shouldStopRetrying_whenAttemptSucceeds() {
        var attempts = new AtomicInteger();
        Runnable recoversOnSecondAttempt = () -> {
            if (attempts.incrementAndGet() == 1) {
                throw EmailFixtures.serverError("request-1");
            }
        };

        Retry.decorateRunnable(retry, recoversOnSecondAttempt).run();

        assertThat(attempts).hasValue(2);
    }

    @Test
    void emailCircuitBreaker_shouldOpen_whenServerErrorsReachThreshold() {
        recordFailures(EmailFixtures.serverError("request-1"), EmailFixtures.MINIMUM_CALLS);

        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
    }

    @Test
    void emailCircuitBreaker_shouldOpen_whenThrottlingReachesThreshold() {
        recordFailures(EmailFixtures.throttled("request-1"), EmailFixtures.MINIMUM_CALLS);

        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
    }

    @Test
    void emailCircuitBreaker_shouldOpen_whenClientFailuresReachThreshold() {
        recordFailures(EmailFixtures.clientFailure(), EmailFixtures.MINIMUM_CALLS);

        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
    }

    @Test
    void emailCircuitBreaker_shouldStayClosed_whenFailuresArePermanent() {
        recordFailures(EmailFixtures.rejected("request-1"), EmailFixtures.SLIDING_WINDOW * 2);

        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        assertThat(circuitBreaker.getMetrics().getNumberOfFailedCalls()).isZero();
    }

    private int attemptsUntilGivingUp(RuntimeException failure) {
        var attempts = new AtomicInteger();
        Runnable alwaysFails = () -> {
            attempts.incrementAndGet();
            throw failure;
        };

        assertThatThrownBy(() -> Retry.decorateRunnable(retry, alwaysFails).run()).isSameAs(failure);
        return attempts.get();
    }

    private void recordFailures(RuntimeException failure, int count) {
        Runnable guarded = CircuitBreaker.decorateRunnable(circuitBreaker, () -> {
            throw failure;
        });
        IntStream.range(0, count).forEach(attempt -> assertThatThrownBy(guarded::run).isSameAs(failure));
    }
}
