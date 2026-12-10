package com.platform.notification.support;

import com.platform.notification.config.NotificationProperties;
import com.platform.notification.service.notification.NotificationTexts;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.context.support.ResourceBundleMessageSource;

public final class NotificationFixtures {

    private static final String MESSAGES_BASENAME = "messages";

    private NotificationFixtures() {}

    public static NotificationTexts englishTexts() {
        return new NotificationTexts(messageSource(), new NotificationProperties(Locale.ENGLISH));
    }

    public static ResourceBundleMessageSource messageSource() {
        var source = new ResourceBundleMessageSource();
        source.setBasename(MESSAGES_BASENAME);
        source.setDefaultEncoding(StandardCharsets.UTF_8.name());
        source.setFallbackToSystemLocale(false);
        source.setAlwaysUseMessageFormat(true);
        return source;
    }
}
