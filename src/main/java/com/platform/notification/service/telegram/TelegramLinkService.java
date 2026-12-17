package com.platform.notification.service.telegram;

import com.platform.notification.entities.recipient.TelegramContact;
import com.platform.notification.entities.telegram.LinkStatus;
import com.platform.notification.logging.LogEvent;
import com.platform.notification.repositories.EnrollmentCodeRepository;
import com.platform.notification.repositories.TelegramLinkRepository;
import com.platform.notification.telegram.IncomingMessage;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class TelegramLinkService {

    private final EnrollmentCodeRepository codeRepository;
    private final TelegramLinkRepository linkRepository;
    private final Clock clock;

    public Optional<UUID> linkByCode(EnrollmentCode code, IncomingMessage chat) {
        var now = clock.instant();
        return codeRepository.consume(code.hash(), now)
                .map(clientId -> link(clientId,
                        new TelegramContact(chat.chatId(), chat.chatName(), LinkStatus.LINKED, now)));
    }

    public Optional<TelegramContact> find(UUID clientId) {
        return linkRepository.find(clientId);
    }

    public void unlink(UUID clientId) {
        if (linkRepository.delete(clientId)) {
            log.atInfo()
                    .addKeyValue("event", LogEvent.TELEGRAM_CHAT_UNLINKED)
                    .addKeyValue("clientId", clientId)
                    .log("Telegram chat unlinked");
        }
    }

    public void markBlocked(UUID clientId, long chatId) {
        if (linkRepository.markBlocked(clientId, chatId)) {
            log.atInfo()
                    .addKeyValue("event", LogEvent.TELEGRAM_CHAT_BLOCKED)
                    .addKeyValue("clientId", clientId)
                    .log("Telegram chat is unreachable; the link is marked blocked");
        }
    }

    private UUID link(UUID clientId, TelegramContact contact) {
        linkRepository.save(clientId, contact);
        log.atInfo()
                .addKeyValue("event", LogEvent.TELEGRAM_CHAT_LINKED)
                .addKeyValue("clientId", clientId)
                .log("Telegram chat linked");
        return clientId;
    }
}
