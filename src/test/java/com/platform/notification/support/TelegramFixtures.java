package com.platform.notification.support;

import com.platform.notification.config.telegram.TelegramProperties;
import com.platform.notification.config.telegram.TelegramProperties.CircuitBreakerSettings;
import java.net.URI;
import java.time.Duration;

public final class TelegramFixtures {

    public static final int MINIMUM_CALLS = 5;
    public static final int SLIDING_WINDOW = 10;

    private static final float FAILURE_RATE_THRESHOLD = 50;
    private static final int HALF_OPEN_CALLS = 1;
    private static final Duration LONG_WAIT = Duration.ofMinutes(1);

    private TelegramFixtures() {}

    public static TelegramProperties properties() {
        return new TelegramProperties(
                "epm-demo/telegram-bot-token",
                "",
                URI.create("https://api.telegram.org"),
                Duration.ofMinutes(5),
                Duration.ofSeconds(20),
                Duration.ofSeconds(10),
                new CircuitBreakerSettings(
                        FAILURE_RATE_THRESHOLD, SLIDING_WINDOW, MINIMUM_CALLS, LONG_WAIT, HALF_OPEN_CALLS));
    }
}
