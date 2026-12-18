package com.platform.notification.config.telegram;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.support.TelegramFixtures;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class TelegramResilienceConfigTest {

    @Test
    void telegramCircuitBreaker_shouldApplyConfiguredSettings_whenBuilt() {
        var settings = TelegramFixtures.properties().circuitBreaker();

        var config = new TelegramResilienceConfig().telegramCircuitBreaker(TelegramFixtures.properties())
                .getCircuitBreakerConfig();

        assertThat(config.getFailureRateThreshold()).isEqualTo(settings.failureRateThreshold());
        assertThat(config.getSlidingWindowSize()).isEqualTo(settings.slidingWindowSize());
        assertThat(config.getMinimumNumberOfCalls()).isEqualTo(settings.minimumNumberOfCalls());
        assertThat(Duration.ofMillis(config.getWaitIntervalFunctionInOpenState().apply(1)))
                .isEqualTo(settings.waitInOpenState());
        assertThat(config.getPermittedNumberOfCallsInHalfOpenState())
                .isEqualTo(settings.permittedCallsInHalfOpenState());
    }
}
