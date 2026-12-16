package com.platform.notification.service.telegram;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.support.MutableClock;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class EnrollmentAttemptLimiterTest {

    private static final long CHAT_ID = 555;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-03-01T12:00:00Z"));
    private final EnrollmentAttemptLimiter limiter = new EnrollmentAttemptLimiter(clock);

    @Test
    void recordFailure_shouldBlockChat_whenMaxFailuresReached() {
        for (var attempt = 1; attempt < EnrollmentAttemptLimiter.MAX_FAILURES; attempt++) {
            assertThat(limiter.recordFailure(CHAT_ID)).isFalse();
        }

        assertThat(limiter.recordFailure(CHAT_ID)).isTrue();
        assertThat(limiter.isBlocked(CHAT_ID)).isTrue();
        assertThat(limiter.isBlocked(CHAT_ID + 1)).isFalse();
    }

    @Test
    void isBlocked_shouldClear_whenWindowPasses() {
        failMaxTimes();

        clock.advance(EnrollmentAttemptLimiter.WINDOW.plusSeconds(1));

        assertThat(limiter.isBlocked(CHAT_ID)).isFalse();
    }

    @Test
    void recordFailure_shouldForgetExpiredFailures_whenCounting() {
        failMaxTimes();
        clock.advance(EnrollmentAttemptLimiter.WINDOW.plusSeconds(1));

        assertThat(limiter.recordFailure(CHAT_ID)).isFalse();
        assertThat(limiter.recordFailure(CHAT_ID + 1)).isFalse();
    }

    @Test
    void recordFailure_shouldKeepRecentFailures_whenOthersExpire() {
        limiter.recordFailure(CHAT_ID);
        clock.advance(Duration.ofMinutes(10));
        for (var attempt = 1; attempt < EnrollmentAttemptLimiter.MAX_FAILURES - 1; attempt++) {
            limiter.recordFailure(CHAT_ID);
        }
        clock.advance(Duration.ofMinutes(6));

        assertThat(limiter.recordFailure(CHAT_ID)).isFalse();
        assertThat(limiter.recordFailure(CHAT_ID)).isTrue();
    }

    private void failMaxTimes() {
        for (var attempt = 0; attempt < EnrollmentAttemptLimiter.MAX_FAILURES; attempt++) {
            limiter.recordFailure(CHAT_ID);
        }
    }
}
