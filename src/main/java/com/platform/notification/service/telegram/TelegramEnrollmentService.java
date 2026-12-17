package com.platform.notification.service.telegram;

import com.platform.notification.dto.EnrollmentDto;
import com.platform.notification.dto.TelegramStateDto;
import com.platform.notification.entities.recipient.TelegramContact;
import com.platform.notification.repositories.EnrollmentCodeRepository;
import com.platform.notification.service.exceptions.TelegramUnavailableException;
import com.platform.notification.telegram.ActiveBot;
import com.platform.notification.telegram.TelegramBot;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TelegramEnrollmentService {

    static final Duration CODE_LIFETIME = Duration.ofMinutes(10);

    private final TelegramBot telegramBot;
    private final TelegramLinkService linkService;
    private final EnrollmentCodeRepository codeRepository;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public TelegramStateDto state(UUID clientId) {
        var bot = telegramBot.active();
        var link = linkService.find(clientId).filter(TelegramContact::isLinked);
        var state = new TelegramStateDto(bot.isPresent(), link.isPresent());
        bot.ifPresent(active -> state.botUsername(active.username()).botLink(active.link()));
        link.ifPresent(linked -> state.chatName(linked.chatName()).linkedAt(linked.linkedAt()));
        return state;
    }

    public EnrollmentDto enroll(UUID clientId) {
        var bot = telegramBot.active().orElseThrow(TelegramUnavailableException::new);
        var code = EnrollmentCode.generate(random);
        var expiresAt = clock.instant().plus(CODE_LIFETIME);
        codeRepository.save(clientId, code.hash(), expiresAt);
        return toEnrollment(bot, code, expiresAt);
    }

    public void unlink(UUID clientId) {
        linkService.unlink(clientId);
    }

    private static EnrollmentDto toEnrollment(ActiveBot bot, EnrollmentCode code, Instant expiresAt) {
        return new EnrollmentDto(code.display(), expiresAt, bot.username(), bot.startLink(code.startParameter()));
    }
}
