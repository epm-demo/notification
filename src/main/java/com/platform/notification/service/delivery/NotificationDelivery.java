package com.platform.notification.service.delivery;

import com.platform.notification.channel.telegram.TelegramDeliveryException;
import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.recipient.Recipient;
import com.platform.notification.logging.LogEvent;
import com.platform.notification.repositories.PreferencesRepository;
import com.platform.notification.service.channel.ChannelRegistry;
import com.platform.notification.service.notification.NotificationKind;
import com.platform.notification.service.notification.NotificationMessage;
import com.platform.notification.service.payload.EventReference;
import com.platform.notification.service.settings.ChannelReadiness;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationDelivery {

    private final PreferencesRepository preferencesRepository;
    private final ChannelReadiness readiness;
    private final ChannelRegistry channelRegistry;

    public Channel deliver(Recipient emailRecipient, NotificationKind kind, NotificationMessage message,
            EventReference event) {
        var isSentByTelegram = telegramRecipient(emailRecipient, kind)
                .map(recipient -> trySendByTelegram(recipient, kind, message, event))
                .orElse(false);
        if (isSentByTelegram) {
            return Channel.TELEGRAM;
        }
        channelRegistry.channelFor(Channel.EMAIL).send(emailRecipient, message, event);
        return Channel.EMAIL;
    }

    private Optional<Recipient> telegramRecipient(Recipient emailRecipient, NotificationKind kind) {
        var clientId = emailRecipient.clientId();
        if (preferencesRepository.find(clientId).getOrDefault(kind, Channel.EMAIL) != Channel.TELEGRAM) {
            return Optional.empty();
        }
        return readiness.readyTelegramLink(clientId)
                .map(link -> new Recipient(
                        clientId, Channel.TELEGRAM, Long.toString(link.chatId()), emailRecipient.name()));
    }

    private boolean trySendByTelegram(Recipient recipient, NotificationKind kind, NotificationMessage message,
            EventReference event) {
        try {
            channelRegistry.channelFor(Channel.TELEGRAM).send(recipient, message, event);
            return true;
        } catch (TelegramDeliveryException e) {
            log.atWarn()
                    .addKeyValue("event", LogEvent.TELEGRAM_FALLBACK_TO_EMAIL)
                    .addKeyValue("eventId", event.eventId())
                    .addKeyValue("kind", kind)
                    .addKeyValue("clientId", recipient.clientId())
                    .addKeyValue("reason", e.getMessage())
                    .log("Telegram could not deliver, sending by email instead");
            return false;
        }
    }
}
