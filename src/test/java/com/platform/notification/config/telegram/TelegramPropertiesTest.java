package com.platform.notification.config.telegram;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.config.telegram.TelegramProperties.CircuitBreakerSettings;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class TelegramPropertiesTest {

    private static final String PREFIX = "notification.telegram.";
    private static final String BREAKER = PREFIX + "circuit-breaker.";

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(TelegramPropertiesConfiguration.class)
            .withPropertyValues(
                    PREFIX + "secret-id=epm-demo/telegram-bot-token",
                    PREFIX + "secrets-endpoint=",
                    PREFIX + "api-base-url=https://api.telegram.org",
                    PREFIX + "token-refresh=PT5M",
                    PREFIX + "poll-timeout=20s",
                    PREFIX + "request-timeout=10s");

    @Test
    void circuitBreaker_shouldBind_whenEverySettingIsSet() {
        withCircuitBreaker().run(context -> assertThat(context.getBean(TelegramProperties.class).circuitBreaker())
                .isEqualTo(new CircuitBreakerSettings(40, 20, 8, Duration.ofSeconds(45), 3)));
    }

    @ParameterizedTest
    @CsvSource({
            "failure-rate-threshold, 0, failureRateThreshold",
            "failure-rate-threshold, 101, failureRateThreshold",
            "sliding-window-size, 0, slidingWindowSize",
            "minimum-number-of-calls, 0, minimumNumberOfCalls",
            "permitted-calls-in-half-open-state, 0, permittedCallsInHalfOpenState"})
    void circuitBreaker_shouldFailStartup_whenSettingIsOutOfRange(String setting, String value, String field) {
        withCircuitBreaker().withPropertyValues(BREAKER + setting + "=" + value)
                .run(context -> assertThat(context).getFailure()
                        .rootCause()
                        .hasMessageContaining("on field 'circuitBreaker." + field + "'"));
    }

    @Test
    void circuitBreaker_shouldFailStartup_whenMissing() {
        contextRunner.run(context -> assertThat(context).getFailure()
                .rootCause()
                .hasMessageContaining("on field 'circuitBreaker'")
                .hasMessageContaining("must not be null"));
    }

    private ApplicationContextRunner withCircuitBreaker() {
        return contextRunner.withPropertyValues(
                BREAKER + "failure-rate-threshold=40",
                BREAKER + "sliding-window-size=20",
                BREAKER + "minimum-number-of-calls=8",
                BREAKER + "wait-in-open-state=45s",
                BREAKER + "permitted-calls-in-half-open-state=3");
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(TelegramProperties.class)
    static class TelegramPropertiesConfiguration {}
}
