package com.platform.notification.service.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.support.NotificationFixtures;
import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Properties;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class NotificationTextsTest {

    private static final String BUNDLE = "/messages.properties";

    @Test
    void resolve_shouldReturnEnglishText_whenDefaultLocaleIsEnglish() {
        var texts = NotificationFixtures.englishTexts();

        var subject = texts.resolve("notification.order-rejected.subject", "SF-1");

        assertThat(subject).isEqualTo("Order SF-1 rejected");
    }

    @Test
    void bundle_shouldDefineSubjectAndBody_forEveryKind() throws IOException {
        var bundle = loadBundle();

        var expectedKeys = Arrays.stream(NotificationKind.values())
                .map(NotificationTextsTest::keyPrefix)
                .flatMap(prefix -> Stream.of(prefix + ".subject", prefix + ".body"))
                .toList();

        assertThat(bundle.stringPropertyNames()).containsAll(expectedKeys);
        assertThat(expectedKeys).allSatisfy(key -> assertThat(bundle.getProperty(key)).isNotBlank());
    }

    private static Properties loadBundle() throws IOException {
        var bundle = new Properties();
        try (var stream = NotificationTextsTest.class.getResourceAsStream(BUNDLE)) {
            assertThat(stream).as("bundle %s on the classpath", BUNDLE).isNotNull();
            bundle.load(stream);
        }
        return bundle;
    }

    private static String keyPrefix(NotificationKind kind) {
        return "notification." + kind.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
