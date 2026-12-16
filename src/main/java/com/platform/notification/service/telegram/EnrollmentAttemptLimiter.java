package com.platform.notification.service.telegram;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class EnrollmentAttemptLimiter {

    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private final Clock clock;
    private final Map<Long, List<Instant>> failuresByChat = new ConcurrentHashMap<>();

    public boolean isBlocked(long chatId) {
        return recentFailures(chatId).size() >= MAX_FAILURES;
    }

    public boolean recordFailure(long chatId) {
        forgetExpired();
        var failures = failuresByChat.compute(chatId, (chat, previous) -> {
            var recent = previous == null ? new ArrayList<Instant>() : new ArrayList<>(previous);
            recent.add(clock.instant());
            return List.copyOf(recent);
        });
        return failures.size() >= MAX_FAILURES;
    }

    private List<Instant> recentFailures(long chatId) {
        var windowStart = clock.instant().minus(WINDOW);
        return failuresByChat.getOrDefault(chatId, List.of())
                .stream()
                .filter(failedAt -> failedAt.isAfter(windowStart))
                .toList();
    }

    private void forgetExpired() {
        var windowStart = clock.instant().minus(WINDOW);
        failuresByChat.replaceAll((chat, failures) -> failures.stream()
                .filter(failedAt -> failedAt.isAfter(windowStart))
                .toList());
        failuresByChat.values().removeIf(List::isEmpty);
    }
}
