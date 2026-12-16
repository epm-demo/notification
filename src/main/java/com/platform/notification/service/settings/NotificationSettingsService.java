package com.platform.notification.service.settings;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.joining;

import com.platform.notification.dto.ChannelCodeDto;
import com.platform.notification.dto.ChannelOptionDto;
import com.platform.notification.dto.NotificationTypeDto;
import com.platform.notification.dto.NotificationTypeOptionDto;
import com.platform.notification.dto.SettingChoiceDto;
import com.platform.notification.dto.SettingDto;
import com.platform.notification.dto.SettingsDto;
import com.platform.notification.dto.SettingsUpdateDto;
import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.repositories.PreferencesRepository;
import com.platform.notification.service.exceptions.ChannelNotReadyException;
import com.platform.notification.service.exceptions.InvalidSettingsException;
import com.platform.notification.service.notification.NotificationKind;
import java.time.Clock;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NotificationSettingsService {

    private final PreferencesRepository preferencesRepository;
    private final ChannelReadiness readiness;
    private final DisplayNames displayNames;
    private final Clock clock;

    public List<NotificationTypeOptionDto> types() {
        return Arrays.stream(NotificationKind.values())
                .map(kind -> new NotificationTypeOptionDto(typeCode(kind), displayNames.of(kind)))
                .toList();
    }

    public List<ChannelOptionDto> channels(UUID clientId) {
        return readiness.readyChannels(clientId)
                .stream()
                .map(channel -> new ChannelOptionDto(channelCode(channel), displayNames.of(channel)))
                .toList();
    }

    public SettingsDto settings(UUID clientId) {
        var preferred = preferencesRepository.find(clientId);
        var ready = readiness.readyChannels(clientId);
        var items = Arrays.stream(NotificationKind.values())
                .map(kind -> setting(kind, preferred.getOrDefault(kind, Channel.EMAIL), ready))
                .toList();
        return new SettingsDto(items);
    }

    public SettingsDto replace(UUID clientId, SettingsUpdateDto update) {
        var choices = toChoices(update.getItems());
        var ready = readiness.readyChannels(clientId);
        choices.values().stream().filter(channel -> !ready.contains(channel)).findFirst().ifPresent(channel -> {
            throw new ChannelNotReadyException(channel);
        });
        preferencesRepository.save(clientId, choices, clock.instant());
        return settings(clientId);
    }

    private static SettingDto setting(NotificationKind kind, Channel preferred, Set<Channel> ready) {
        var effective = ready.contains(preferred) ? preferred : Channel.EMAIL;
        return new SettingDto(typeCode(kind), channelCode(effective), channelCode(preferred), effective != preferred);
    }

    private static Map<NotificationKind, Channel> toChoices(List<SettingChoiceDto> items) {
        var named = items.stream().filter(Objects::nonNull).toList();
        rejectDuplicates(named);
        var choices = new EnumMap<NotificationKind, Channel>(NotificationKind.class);
        named.forEach(item -> choices.put(
                NotificationKind.valueOf(item.getType().name()), Channel.valueOf(item.getChannel().name())));
        rejectMissing(choices);
        return choices;
    }

    private static void rejectDuplicates(List<SettingChoiceDto> items) {
        var repeated = items.stream()
                .collect(groupingBy(SettingChoiceDto::getType, counting()))
                .entrySet()
                .stream()
                .filter(entry -> entry.getValue() > 1)
                .map(entry -> entry.getKey().name())
                .sorted()
                .collect(joining(", "));
        if (!repeated.isEmpty()) {
            throw InvalidSettingsException.duplicateTypes(repeated);
        }
    }

    private static void rejectMissing(Map<NotificationKind, Channel> choices) {
        var missing = Arrays.stream(NotificationKind.values())
                .filter(kind -> !choices.containsKey(kind))
                .map(Enum::name)
                .collect(joining(", "));
        if (!missing.isEmpty()) {
            throw InvalidSettingsException.missingTypes(missing);
        }
    }

    private static NotificationTypeDto typeCode(NotificationKind kind) {
        return NotificationTypeDto.valueOf(kind.name());
    }

    private static ChannelCodeDto channelCode(Channel channel) {
        return ChannelCodeDto.valueOf(channel.name());
    }
}
