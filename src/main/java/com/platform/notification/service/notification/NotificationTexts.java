package com.platform.notification.service.notification;

import com.platform.notification.config.NotificationProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class NotificationTexts {

    private final MessageSource messageSource;
    private final NotificationProperties properties;

    public String resolve(String key, Object... args) {
        return messageSource.getMessage(key, args, properties.locale());
    }
}
