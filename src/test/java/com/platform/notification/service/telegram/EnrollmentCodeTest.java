package com.platform.notification.service.telegram;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class EnrollmentCodeTest {

    @Test
    void generate_shouldProduceParseableCrockfordCode() {
        var code = EnrollmentCode.generate(new SplittableRandom(7));

        assertThat(code.startParameter()).matches("[0-9A-HJKMNP-TV-Z]{8}");
        assertThat(EnrollmentCode.parse(code.display())).get()
                .extracting(EnrollmentCode::hash)
                .isEqualTo(code.hash());
    }

    @Test
    void parse_shouldNormaliseSeparatorsCaseAndLookalikes_whenTypedByHand() {
        var typed = EnrollmentCode.parse(" abcd-ol1i ");

        assertThat(typed).get().extracting(EnrollmentCode::startParameter).isEqualTo("ABCD0111");
    }

    @Test
    void parse_shouldRejectText_whenNotAValidCode() {
        assertThat(EnrollmentCode.parse("ABCD123")).isEmpty();
        assertThat(EnrollmentCode.parse("ABCD1234U")).isEmpty();
        assertThat(EnrollmentCode.parse("ABCDU234")).isEmpty();
        assertThat(EnrollmentCode.parse("")).isEmpty();
    }

    @Test
    void display_shouldGroupInFours() {
        assertThat(EnrollmentCode.parse("ABCD2345")).get().extracting(EnrollmentCode::display).isEqualTo("ABCD-2345");
    }

    @Test
    void hash_shouldBeSha256Hex_andHideCodeFromToString() {
        var code = EnrollmentCode.parse("ABCD2345").orElseThrow();

        assertThat(code.hash()).hasSize(64).isHexadecimal().doesNotContain("ABCD2345");
        assertThat(code).hasToString("EnrollmentCode[redacted]");
    }
}
