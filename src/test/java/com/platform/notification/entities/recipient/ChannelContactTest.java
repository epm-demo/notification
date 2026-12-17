package com.platform.notification.entities.recipient;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.entities.telegram.LinkStatus;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ChannelContactTest {

    @Test
    void isDeliverable_shouldBeTrue_whenEmailContact() {
        assertThat(new EmailContact("jane.doe@example.com").isDeliverable()).isTrue();
    }

    @Test
    void isDeliverable_shouldBeTrue_whenTelegramContactIsLinked() {
        assertThat(telegram(LinkStatus.LINKED).isDeliverable()).isTrue();
    }

    @Test
    void isDeliverable_shouldBeFalse_whenTelegramContactIsBlocked() {
        assertThat(telegram(LinkStatus.BLOCKED).isDeliverable()).isFalse();
    }

    private static TelegramContact telegram(LinkStatus status) {
        return new TelegramContact(555, "Jane Doe", status, Instant.EPOCH);
    }
}
