package com.platform.notification.config.telegram;

import com.platform.notification.telegram.TelegramApiException;
import com.platform.notification.telegram.TelegramTransportException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import java.util.function.Predicate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TelegramResilienceConfig {

    private static final String TELEGRAM = "telegram";
    private static final int FIRST_SERVER_ERROR_CODE = 500;

    @Bean
    public CircuitBreaker telegramCircuitBreaker(TelegramProperties properties) {
        var settings = properties.circuitBreaker();
        var config = CircuitBreakerConfig.custom()
                .failureRateThreshold(settings.failureRateThreshold())
                .slidingWindowSize(settings.slidingWindowSize())
                .minimumNumberOfCalls(settings.minimumNumberOfCalls())
                .waitDurationInOpenState(settings.waitInOpenState())
                .permittedNumberOfCallsInHalfOpenState(settings.permittedCallsInHalfOpenState())
                .ignoreException(Predicate.not(TelegramResilienceConfig::isTransientFailure))
                .build();
        return CircuitBreaker.of(TELEGRAM, config);
    }

    static boolean isTransientFailure(Throwable failure) {
        return switch (failure) {
            case TelegramTransportException transportFailure -> !transportFailure.isInterrupted();
            case TelegramApiException apiFailure -> apiFailure.isRateLimited()
                    || apiFailure.errorCode() >= FIRST_SERVER_ERROR_CODE;
            default -> false;
        };
    }
}
