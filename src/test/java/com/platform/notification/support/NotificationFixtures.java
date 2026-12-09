package com.platform.notification.support;

import com.platform.notification.config.NotificationProperties;
import com.platform.notification.domain.recipient.Channel;
import com.platform.notification.service.notification.NotificationKind;
import com.platform.notification.service.notification.NotificationTexts;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.context.support.ResourceBundleMessageSource;

public final class NotificationFixtures {

    private static final String MESSAGES_BASENAME = "messages";

    private NotificationFixtures() {}

    public static NotificationProperties everyKindRoutedTo(List<Channel> channels) {
        Map<NotificationKind, List<Channel>> routing = new EnumMap<>(NotificationKind.class);
        Arrays.stream(NotificationKind.values()).forEach(kind -> routing.put(kind, channels));
        return new NotificationProperties(routing, Locale.ENGLISH);
    }

    public static NotificationTexts englishTexts() {
        return new NotificationTexts(messageSource(), everyKindRoutedTo(List.of(Channel.EMAIL)));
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
