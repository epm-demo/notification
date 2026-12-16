package com.platform.notification.service.telegram;

import com.platform.notification.entities.recipient.Recipient;
import com.platform.notification.entities.telegram.TelegramLink;
import com.platform.notification.logging.LogEvent;
import com.platform.notification.repositories.RecipientRepository;
import com.platform.notification.service.notification.NotificationTexts;
import com.platform.notification.telegram.ActiveBot;
import com.platform.notification.telegram.IncomingMessage;
import com.platform.notification.telegram.IncomingMessageHandler;
import com.platform.notification.telegram.TelegramApiException;
import com.platform.notification.telegram.TelegramBotApi;
import com.platform.notification.telegram.TelegramTransportException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class EnrollmentChatHandler implements IncomingMessageHandler {

    private static final String START_COMMAND = "/start";

    private final TelegramLinkService linkService;
    private final EnrollmentAttemptLimiter attemptLimiter;
    private final RecipientRepository recipientRepository;
    private final TelegramBotApi botApi;
    private final NotificationTexts texts;

    @Override
    public void handle(ActiveBot bot, IncomingMessage message) {
        EnrollmentCode.parse(commandArgument(message.text()))
                .ifPresentOrElse(
                        code -> enroll(bot, message, code),
                        () -> reply(bot, message, texts.resolve("telegram.reply.help")));
    }

    private void enroll(ActiveBot bot, IncomingMessage message, EnrollmentCode code) {
        if (attemptLimiter.isBlocked(message.chatId())) {
            return;
        }
        linkService.linkByCode(code, message)
                .ifPresentOrElse(
                        link -> reply(bot, message, linkedReply(link)),
                        () -> reject(bot, message));
    }

    private void reject(ActiveBot bot, IncomingMessage message) {
        var isNowBlocked = attemptLimiter.recordFailure(message.chatId());
        log.atInfo()
                .addKeyValue("event", LogEvent.TELEGRAM_ENROLLMENT_REJECTED)
                .addKeyValue("throttled", isNowBlocked)
                .log("A Telegram enrollment code was missing, used or expired");
        if (linkService.wasLinkedRecently(message.chatId())) {
            return;
        }
        var key = isNowBlocked ? "telegram.reply.too-many-attempts" : "telegram.reply.invalid-code";
        reply(bot, message, texts.resolve(key));
    }

    private String linkedReply(TelegramLink link) {
        return recipientRepository.findByClientId(link.clientId())
                .map(Recipient::name)
                .map(name -> texts.resolve("telegram.reply.linked", name))
                .orElseGet(() -> texts.resolve("telegram.reply.linked-unnamed"));
    }

    private void reply(ActiveBot bot, IncomingMessage message, String text) {
        try {
            botApi.sendMessage(bot.token(), message.chatId(), text);
        } catch (TelegramApiException | TelegramTransportException e) {
            log.atWarn()
                    .addKeyValue("event", LogEvent.TELEGRAM_REPLY_FAILED)
                    .addKeyValue("reason", e.getMessage())
                    .log("The bot could not reply to a chat");
        }
    }

    private static String commandArgument(String text) {
        var stripped = text.strip();
        return stripped.startsWith(START_COMMAND) ? stripped.substring(START_COMMAND.length()) : stripped;
    }
}
