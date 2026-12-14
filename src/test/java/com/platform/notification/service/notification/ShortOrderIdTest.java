package com.platform.notification.service.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ShortOrderIdTest {

    @Test
    void of_shouldReturnLastEightCharacters_whenIdIsLonger() {
        assertThat(ShortOrderId.of("a1b2c3d4-5e6f-4a7b-8c9d-0e1f2a3b4c5d")).isEqualTo("2a3b4c5d");
    }

    @Test
    void of_shouldReturnWholeId_whenIdIsShorterThanEightCharacters() {
        assertThat(ShortOrderId.of("SF-1")).isEqualTo("SF-1");
    }

    @Test
    void of_shouldReturnDistinctIds_whenUuidV7sShareTheSameMillisecond() {
        var firstOrderId = "01a268b3-0000-7000-8000-3f9a1c2b4d5e";
        var secondOrderId = "01a268b3-0000-7000-8000-9e8d7c6b5a40";

        assertThat(ShortOrderId.of(firstOrderId)).isNotEqualTo(ShortOrderId.of(secondOrderId));
    }
}
