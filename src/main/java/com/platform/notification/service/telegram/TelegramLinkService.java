package com.platform.notification.service.telegram;

import com.platform.notification.entities.telegram.LinkStatus;
import com.platform.notification.entities.telegram.TelegramLink;
import com.platform.notification.logging.LogEvent;
import com.platform.notification.repositories.EnrollmentCodeRepository;
import com.platform.notification.repositories.TelegramLinkRepository;
import com.platform.notification.telegram.IncomingMessage;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class TelegramLinkService {

    static final Duration REPLAY_GRACE = Duration.ofMinutes(10);

    private final EnrollmentCodeRepository codeRepository;
    private final TelegramLinkRepository linkRepository;
    private final Clock clock;

    public Optional<TelegramLink> linkByCode(EnrollmentCode code, IncomingMessage chat) {
        var now = clock.instant();
        return codeRepository.consume(code.hash(), now)
                .map(clientId -> new TelegramLink(clientId, chat.chatId(), chat.chatName(), LinkStatus.LINKED, now))
                .map(this::link);
    }

    public Optional<TelegramLink> find(UUID clientId) {
        return linkRepository.find(clientId);
    }

    public boolean wasLinkedRecently(long chatId) {
        var graceStart = clock.instant().minus(REPLAY_GRACE);
        return linkRepository.findChatOwner(chatId).filter(owner -> owner.linkedAt().isAfter(graceStart)).isPresent();
    }

    public void unlink(UUID clientId) {
        linkRepository.find(clientId).ifPresent(link -> {
            linkRepository.delete(link);
            log.atInfo()
                    .addKeyValue("event", LogEvent.TELEGRAM_CHAT_UNLINKED)
                    .addKeyValue("clientId", clientId)
                    .log("Telegram chat unlinked");
        });
    }

    public void markBlocked(UUID clientId) {
        linkRepository.find(clientId).filter(TelegramLink::isLinked).ifPresent(link -> {
            linkRepository.saveClientItem(link.blocked());
            log.atInfo()
                    .addKeyValue("event", LogEvent.TELEGRAM_CHAT_BLOCKED)
                    .addKeyValue("clientId", clientId)
                    .log("Telegram chat is unreachable; the link is marked blocked and email is used");
        });
    }

    private TelegramLink link(TelegramLink link) {
        releaseChatFromPreviousOwner(link);
        linkRepository.find(link.clientId())
                .filter(previous -> previous.chatId() != link.chatId())
                .ifPresent(linkRepository::delete);
        linkRepository.save(link);
        log.atInfo()
                .addKeyValue("event", LogEvent.TELEGRAM_CHAT_LINKED)
                .addKeyValue("clientId", link.clientId())
                .log("Telegram chat linked");
        return link;
    }

    private void releaseChatFromPreviousOwner(TelegramLink link) {
        linkRepository.findChatOwner(link.chatId())
                .filter(owner -> !owner.clientId().equals(link.clientId()))
                .ifPresent(owner -> linkRepository.deleteClientItem(owner.clientId()));
    }
}
