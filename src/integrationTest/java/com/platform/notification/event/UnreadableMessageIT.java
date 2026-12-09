package com.platform.notification.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.platform.notification.support.IntegrationTest;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class UnreadableMessageIT extends IntegrationTest {

    private static final Duration DEAD_LETTER_TIMEOUT = Duration.ofSeconds(90);
    private static final Duration DEAD_LETTER_POLL_INTERVAL = Duration.ofSeconds(1);

    @Test
    void consume_shouldMoveMessageToDeadLetterQueue_whenBodyIsNotAnEnvelope(CapturedOutput output) {
        var poisonBody = "this is not an event envelope " + UUID.randomUUID();

        bus.publish("ClientChanged", poisonBody);

        await().atMost(DEAD_LETTER_TIMEOUT)
                .pollInterval(DEAD_LETTER_POLL_INTERVAL)
                .untilAsserted(() -> assertThat(bus.peekDeadLetterBodies()).contains(poisonBody));
        assertThat(output.getAll()).contains("QUEUE_MESSAGE_UNPROCESSABLE");
    }
}
