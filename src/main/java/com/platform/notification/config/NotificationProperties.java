package com.platform.notification.config;

import com.platform.notification.domain.recipient.Channel;
import com.platform.notification.service.notification.NotificationKind;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("notification")
public record NotificationProperties(
        @NotNull Map<NotificationKind, @NotEmpty List<@NotNull Channel>> routing,
        @NotNull Locale locale) {

    @AssertTrue(message = "must route every notification kind to at least one channel")
    public boolean isEveryKindRouted() {
        return routing != null && Arrays.stream(NotificationKind.values()).allMatch(routing::containsKey);
    }

    @AssertTrue(message = "must not list the same channel twice in one route")
    public boolean isEveryRouteFreeOfDuplicates() {
        return routing == null || routing.values()
                .stream()
                .filter(Objects::nonNull)
                .allMatch(channels -> channels.stream().distinct().count() == channels.size());
    }

    public List<Channel> channelsFor(NotificationKind kind) {
        return routing.get(kind);
    }
}
