package com.platform.notification.service.payload;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DecimalStringTest {

    @ParameterizedTest
    @ValueSource(strings = {"0", "2", "12", "10200.00", "0.5"})
    void pattern_shouldMatch_whenValueIsNonNegativeDecimal(String value) {
        assertThat(value).matches(DecimalString.PATTERN);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "-1", "+1", "1.", ".5", "1e3", "1,5", "abc", " 1"})
    void pattern_shouldNotMatch_whenValueIsNotPlainDecimal(String value) {
        assertThat(value).doesNotMatch(DecimalString.PATTERN);
    }
}
