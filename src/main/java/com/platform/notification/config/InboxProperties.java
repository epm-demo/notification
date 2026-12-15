package com.platform.notification.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("notification.inbox")
public record InboxProperties(@NotNull Duration ttl) {

    @AssertTrue(message = "ttl must be positive")
    public boolean isTtlPositive() {
        return ttl != null && ttl.isPositive();
    }
}
