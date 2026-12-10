package com.platform.notification.config;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.Locale;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NotificationPropertiesTest {

    private static ValidatorFactory validatorFactory;

    private Validator validator;

    @BeforeAll
    static void createValidatorFactory() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
    }

    @AfterAll
    static void closeValidatorFactory() {
        validatorFactory.close();
    }

    @BeforeEach
    void setUp() {
        validator = validatorFactory.getValidator();
    }

    @Test
    void validate_shouldPass_whenLocaleIsSet() {
        var properties = new NotificationProperties(Locale.ENGLISH);

        assertThat(validator.validate(properties)).isEmpty();
    }

    @Test
    void validate_shouldRejectLocale_whenLocaleIsMissing() {
        var properties = new NotificationProperties(null);

        assertThat(validator.validate(properties))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("locale");
    }
}
