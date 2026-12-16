package com.platform.notification.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class BotTokenTest {

    private static final String VALUE = "123456789:AAH-fake_TokenValue";

    @Test
    void toString_shouldNotRevealValue_whenPrinted() {
        assertThat(new BotToken(VALUE)).hasToString("BotToken[redacted]");
    }

    @Test
    void equals_shouldCompareValues_whenSameValue() {
        assertThat(new BotToken(VALUE)).isEqualTo(new BotToken(VALUE)).hasSameHashCodeAs(new BotToken(VALUE));
    }

    @Test
    void equals_shouldDiffer_whenValuesDiffer() {
        assertThat(new BotToken(VALUE)).isNotEqualTo(new BotToken(VALUE + "x")).isNotEqualTo(VALUE);
    }

    @Test
    void constructor_shouldReject_whenBlank() {
        assertThatThrownBy(() -> new BotToken(" ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void constructor_shouldReject_whenNull() {
        assertThatThrownBy(() -> new BotToken(null)).isInstanceOf(IllegalArgumentException.class);
    }
}
