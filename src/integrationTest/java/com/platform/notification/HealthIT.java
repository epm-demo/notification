package com.platform.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.support.IntegrationTest;
import org.junit.jupiter.api.Test;

class HealthIT extends IntegrationTest {

    @Test
    void health_shouldReportUp_whenApplicationStarts() {
        var response = mvc.get().uri("/actuator/health").exchange();

        assertThat(response).hasStatusOk().bodyJson().extractingPath("$.status").isEqualTo("UP");
    }
}
