package com.platform.notification.service.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.support.NotificationFixtures;
import java.util.Locale;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class NotificationTextsTest {

    private final NotificationTexts texts = NotificationFixtures.englishTexts();

    @ParameterizedTest
    @EnumSource(NotificationKind.class)
    void resolve_shouldReturnSubjectAndBody_whenKeyBelongsToAnyNotificationKind(NotificationKind kind) {
        var prefix = "notification." + kind.name().toLowerCase(Locale.ROOT).replace('_', '-');

        assertThat(texts.resolve(prefix + ".subject")).isNotBlank();
        assertThat(texts.resolve(prefix + ".body")).isNotBlank();
    }
}
