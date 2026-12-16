package com.platform.notification.service.settings;

import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.telegram.TelegramLink;
import com.platform.notification.repositories.TelegramLinkRepository;
import com.platform.notification.telegram.TelegramBot;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ChannelReadiness {

    private final TelegramBot telegramBot;
    private final TelegramLinkRepository linkRepository;

    public Set<Channel> readyChannels(UUID clientId) {
        var ready = EnumSet.of(Channel.EMAIL);
        readyTelegramLink(clientId).ifPresent(link -> ready.add(Channel.TELEGRAM));
        return ready;
    }

    public Optional<TelegramLink> readyTelegramLink(UUID clientId) {
        if (!telegramBot.isActive()) {
            return Optional.empty();
        }
        return linkRepository.find(clientId).filter(TelegramLink::isLinked);
    }
}
