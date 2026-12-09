package com.platform.notification.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.domain.recipient.Channel;
import com.platform.notification.service.notification.NotificationKind;
import com.platform.notification.support.NotificationFixtures;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NotificationPropertiesTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void validate_shouldPass_whenEveryKindIsRouted() {
        var properties = NotificationFixtures.everyKindRoutedTo(List.of(Channel.EMAIL));

        assertThat(validator.validate(properties)).isEmpty();
    }

    @Test
    void validate_shouldFail_whenKindIsNotRouted() {
        var properties = new NotificationProperties(
                Map.of(NotificationKind.ORDER_ACCEPTED, List.of(Channel.EMAIL)), Locale.ENGLISH);

        assertThat(validator.validate(properties))
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("must route every notification kind to at least one channel");
    }

    @Test
    void validate_shouldFail_whenKindIsRoutedToNoChannel() {
        var properties = new NotificationProperties(
                Map.of(NotificationKind.ORDER_ACCEPTED, List.of(Channel.EMAIL),
                        NotificationKind.ORDER_REJECTED, List.of(),
                        NotificationKind.REPORT_READY, List.of(Channel.EMAIL)),
                Locale.ENGLISH);

        assertThat(validator.validate(properties))
                .extracting(violation -> violation.getPropertyPath().toString())
                .singleElement()
                .asString()
                .startsWith("routing");
    }

    @Test
    void validate_shouldFail_whenRouteListsSameChannelTwice() {
        var properties = NotificationFixtures.everyKindRoutedTo(List.of(Channel.EMAIL, Channel.EMAIL));

        assertThat(validator.validate(properties))
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("must not list the same channel twice in one route");
    }

    @Test
    void validate_shouldReportOnlyMissingRoute_whenRoutingIsNull() {
        var properties = new NotificationProperties(null, Locale.ENGLISH);

        assertThat(validator.validate(properties))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactlyInAnyOrder("routing", "everyKindRouted");
    }

    @Test
    void channelsFor_shouldReturnRoutedChannels_whenKindIsRouted() {
        var properties = NotificationFixtures.everyKindRoutedTo(List.of(Channel.EMAIL));

        assertThat(properties.channelsFor(NotificationKind.REPORT_READY)).containsExactly(Channel.EMAIL);
    }
}
