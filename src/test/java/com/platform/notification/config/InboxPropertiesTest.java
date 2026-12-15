package com.platform.notification.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class InboxPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(InboxPropertiesConfiguration.class);

    @Test
    void ttl_shouldBind_whenPositive() {
        contextRunner.withPropertyValues("notification.inbox.ttl=P14D")
                .run(context -> assertThat(context.getBean(InboxProperties.class).ttl())
                        .isEqualTo(Duration.ofDays(14)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"PT0S", "-PT1S"})
    void ttl_shouldFailStartup_whenNotPositive(String ttl) {
        contextRunner.withPropertyValues("notification.inbox.ttl=" + ttl)
                .run(context -> assertThat(context).getFailure()
                        .rootCause()
                        .hasMessageContaining("ttl must be positive"));
    }

    @Test
    void ttl_shouldFailStartup_whenMissing() {
        contextRunner.run(context -> assertThat(context).getFailure()
                .rootCause()
                .hasMessageContaining("on field 'ttl'")
                .hasMessageContaining("must not be null"));
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(InboxProperties.class)
    static class InboxPropertiesConfiguration {}
}
