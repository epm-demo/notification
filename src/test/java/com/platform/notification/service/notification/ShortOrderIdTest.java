package com.platform.notification.service.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ShortOrderIdTest {

    @Test
    void of_shouldReturnFirstEightCharacters_whenIdIsLonger() {
        assertThat(ShortOrderId.of("a1b2c3d4-5e6f-4a7b-8c9d-0e1f2a3b4c5d")).isEqualTo("a1b2c3d4");
    }

    @Test
    void of_shouldReturnWholeId_whenIdIsShorterThanEightCharacters() {
        assertThat(ShortOrderId.of("SF-1")).isEqualTo("SF-1");
    }
}
