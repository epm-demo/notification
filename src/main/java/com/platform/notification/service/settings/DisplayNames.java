package com.platform.notification.service.settings;

import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.service.notification.NotificationKind;
import com.platform.notification.service.notification.NotificationTexts;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DisplayNames {

    private final NotificationTexts texts;

    public String of(NotificationKind kind) {
        return texts.resolve("notification.type." + kebab(kind));
    }

    public String of(Channel channel) {
        return texts.resolve("notification.channel." + kebab(channel));
    }

    private static String kebab(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
