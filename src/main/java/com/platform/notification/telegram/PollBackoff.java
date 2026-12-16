package com.platform.notification.telegram;

import com.platform.notification.logging.LogEvent;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import lombok.extern.slf4j.Slf4j;

@Slf4j
class PollBackoff {

    static final Duration CONFLICT_INITIAL = Duration.ofSeconds(2);
    static final Duration CONFLICT_MAX = Duration.ofSeconds(60);
    static final Duration FAILURE_INITIAL = Duration.ofSeconds(1);
    static final Duration FAILURE_MAX = Duration.ofSeconds(30);
    static final Duration CONFLICT_WARN_AFTER = Duration.ofMinutes(10);
    static final Duration RATE_LIMIT_DEFAULT = Duration.ofSeconds(1);
    static final double JITTER = 0.2;
    private static final int MAX_DOUBLINGS = 10;

    private enum Streak {
        NONE,
        CONFLICT,
        FAILURE
    }

    private final Clock clock;
    private Streak streak = Streak.NONE;
    private int attempts;
    private Instant streakStartedAt;
    private boolean persistentConflictReported;

    PollBackoff(Clock clock) {
        this.clock = clock;
        this.streakStartedAt = clock.instant();
    }

    Duration conflict() {
        if (streak != Streak.CONFLICT) {
            begin(Streak.CONFLICT);
            log.atInfo()
                    .addKeyValue("event", LogEvent.TELEGRAM_POLL_CONFLICT)
                    .log("Another getUpdates request holds the bot, backing off");
        } else if (!persistentConflictReported && hasLastedLongerThan(CONFLICT_WARN_AFTER)) {
            persistentConflictReported = true;
            log.atWarn()
                    .addKeyValue("event", LogEvent.TELEGRAM_POLL_CONFLICT_PERSISTS)
                    .log("getUpdates conflicts for over 10 minutes; another consumer may use the same bot token");
        }
        return withJitter(exponential(CONFLICT_INITIAL, CONFLICT_MAX));
    }

    Duration failure(String reason) {
        if (streak != Streak.FAILURE) {
            begin(Streak.FAILURE);
            log.atWarn()
                    .addKeyValue("event", LogEvent.TELEGRAM_POLL_FAILING)
                    .addKeyValue("reason", TokenRedactor.redact(reason))
                    .log("getUpdates is failing, backing off");
        }
        return exponential(FAILURE_INITIAL, FAILURE_MAX);
    }

    Duration rateLimited(Optional<Duration> retryAfter) {
        var pause = retryAfter.orElse(RATE_LIMIT_DEFAULT);
        log.atInfo()
                .addKeyValue("event", LogEvent.TELEGRAM_POLL_RATE_LIMITED)
                .addKeyValue("retryAfterSeconds", pause.toSeconds())
                .log("getUpdates is rate limited");
        return pause;
    }

    void recovered() {
        if (streak == Streak.NONE) {
            return;
        }
        log.atInfo()
                .addKeyValue("event", LogEvent.TELEGRAM_POLL_RECOVERED)
                .addKeyValue("after", streak)
                .log("getUpdates recovered");
        streak = Streak.NONE;
        attempts = 0;
        persistentConflictReported = false;
    }

    private void begin(Streak next) {
        streak = next;
        attempts = 0;
        streakStartedAt = clock.instant();
        persistentConflictReported = false;
    }

    private boolean hasLastedLongerThan(Duration limit) {
        return Duration.between(streakStartedAt, clock.instant()).compareTo(limit) > 0;
    }

    private Duration exponential(Duration initial, Duration max) {
        var doubled = initial.multipliedBy(1L << Math.min(attempts, MAX_DOUBLINGS));
        attempts++;
        return doubled.compareTo(max) > 0 ? max : doubled;
    }

    private static Duration withJitter(Duration base) {
        var factor = 1 + ThreadLocalRandom.current().nextDouble(-JITTER, JITTER);
        return Duration.ofMillis(Math.round(base.toMillis() * factor));
    }
}
