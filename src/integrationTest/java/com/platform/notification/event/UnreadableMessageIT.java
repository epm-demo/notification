package com.platform.notification.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.platform.notification.support.IntegrationTest;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class UnreadableMessageIT extends IntegrationTest {

    private static final Duration LOG_TIMEOUT = Duration.ofSeconds(20);
    private static final Duration HOLD_PERIOD = Duration.ofSeconds(4);

    @Test
    void consume_shouldLeaveMessageOnQueue_whenBodyIsNotAnEnvelope(CapturedOutput output) {
        bus.publish("ClientChanged", "this is not an event envelope");

        await().atMost(LOG_TIMEOUT).until(() -> output.getAll().contains("QUEUE_MESSAGE_UNPROCESSABLE"));
        await().during(HOLD_PERIOD)
                .atMost(LOG_TIMEOUT)
                .untilAsserted(() -> assertThat(bus.queueDepth() + bus.deadLetterQueueDepth()).isPositive());
    }
}
