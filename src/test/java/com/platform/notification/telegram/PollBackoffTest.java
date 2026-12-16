package com.platform.notification.telegram;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.support.MutableClock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class PollBackoffTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-03-01T12:00:00Z"));
    private final PollBackoff backoff = new PollBackoff(clock);

    @Test
    void conflict_shouldDoubleWithJitterUpToCap_whenRepeated() {
        var pauses = List.of(backoff.conflict(), backoff.conflict(), backoff.conflict());
        for (var attempt = 0; attempt < 10; attempt++) {
            backoff.conflict();
        }

        assertThat(pauses.get(0)).isBetween(Duration.ofMillis(1_600), Duration.ofMillis(2_400));
        assertThat(pauses.get(1)).isBetween(Duration.ofMillis(3_200), Duration.ofMillis(4_800));
        assertThat(pauses.get(2)).isBetween(Duration.ofMillis(6_400), Duration.ofMillis(9_600));
        assertThat(backoff.conflict()).isBetween(Duration.ofSeconds(48), Duration.ofSeconds(72));
    }

    @Test
    void conflict_shouldLogInfoOnceAndWarnAfterTenMinutes_whenConflictPersists(CapturedOutput output) {
        backoff.conflict();
        backoff.conflict();
        clock.advance(Duration.ofMinutes(11));
        backoff.conflict();
        backoff.conflict();

        assertThat(linesWith(output, "\"TELEGRAM_POLL_CONFLICT\"")).hasSize(1);
        assertThat(linesWith(output, "TELEGRAM_POLL_CONFLICT_PERSISTS")).singleElement()
                .satisfies(line -> assertThat(line).contains("WARN"));
    }

    @Test
    void failure_shouldDoubleUpToThirtySecondsAndWarnOnce_whenRepeated(CapturedOutput output) {
        var first = backoff.failure("Telegram getUpdates failed with 500");
        var second = backoff.failure("again");
        for (var attempt = 0; attempt < 10; attempt++) {
            backoff.failure("again");
        }

        assertThat(first).isEqualTo(Duration.ofSeconds(1));
        assertThat(second).isEqualTo(Duration.ofSeconds(2));
        assertThat(backoff.failure("again")).isEqualTo(Duration.ofSeconds(30));
        assertThat(linesWith(output, "TELEGRAM_POLL_FAILING")).hasSize(1);
    }

    @Test
    void failure_shouldRedactReason_whenReasonHasToken(CapturedOutput output) {
        backoff.failure("POST /bot123456789:AAH-fake_Token/getUpdates");

        assertThat(output.getAll()).doesNotContain("AAH-fake_Token");
    }

    @Test
    void recovered_shouldResetAndLog_whenStreakEnds(CapturedOutput output) {
        backoff.failure("down");
        backoff.failure("down");

        backoff.recovered();

        assertThat(linesWith(output, "TELEGRAM_POLL_RECOVERED")).hasSize(1);
        assertThat(backoff.failure("down")).isEqualTo(Duration.ofSeconds(1));
    }

    @Test
    void recovered_shouldStaySilent_whenNoStreak(CapturedOutput output) {
        backoff.recovered();

        assertThat(linesWith(output, "TELEGRAM_POLL_RECOVERED")).isEmpty();
    }

    @Test
    void streak_shouldRestart_whenKindChanges(CapturedOutput output) {
        backoff.conflict();
        backoff.conflict();

        var afterSwitch = backoff.failure("down");
        backoff.conflict();

        assertThat(afterSwitch).isEqualTo(Duration.ofSeconds(1));
        assertThat(linesWith(output, "\"TELEGRAM_POLL_CONFLICT\"")).hasSize(2);
    }

    @Test
    void rateLimited_shouldUseRetryAfter_whenGiven() {
        assertThat(backoff.rateLimited(Optional.of(Duration.ofSeconds(7)))).isEqualTo(Duration.ofSeconds(7));
        assertThat(backoff.rateLimited(Optional.empty())).isEqualTo(Duration.ofSeconds(1));
    }

    private static List<String> linesWith(CapturedOutput output, String event) {
        return output.getAll().lines().filter(line -> line.contains(event)).toList();
    }
}
