package com.platform.notification.channel.telegram;

import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.recipient.ChannelContact;
import com.platform.notification.entities.recipient.TelegramContact;
import com.platform.notification.service.channel.NotificationChannel;
import com.platform.notification.service.notification.NotificationMessage;
import com.platform.notification.service.payload.EventReference;
import com.platform.notification.service.telegram.TelegramLinkService;
import com.platform.notification.telegram.ActiveBot;
import com.platform.notification.telegram.TelegramApiException;
import com.platform.notification.telegram.TelegramBot;
import com.platform.notification.telegram.TelegramBotApi;
import com.platform.notification.telegram.TelegramTransportException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.time.Duration;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TelegramChannel implements NotificationChannel {

    static final int MAX_TEXT_LENGTH = 4096;
    static final Duration MAX_RETRY_WAIT = Duration.ofSeconds(5);

    private final TelegramBot telegramBot;
    private final TelegramBotApi botApi;
    private final TelegramLinkService linkService;
    private final CircuitBreaker telegramCircuitBreaker;

    @Override
    public Channel channel() {
        return Channel.TELEGRAM;
    }

    @Override
    public void send(UUID clientId, ChannelContact contact, NotificationMessage message, EventReference event) {
        var chatId = TelegramContact.class.cast(contact).chatId();
        var bot = telegramBot.active().orElseThrow(() -> new TelegramDeliveryException("Telegram is not active"));
        var text = message.subject() + "\n\n" + message.body();
        if (text.length() > MAX_TEXT_LENGTH) {
            throw new TelegramDeliveryException("The message is longer than Telegram allows");
        }
        try {
            telegramCircuitBreaker.executeRunnable(
                    () -> sendRetryingOnceWhenBrieflyLimited(bot, chatId, text));
        } catch (TelegramApiException e) {
            if (e.isChatUnreachable()) {
                linkService.markBlocked(clientId, chatId);
            }
            throw new TelegramDeliveryException(e);
        } catch (TelegramTransportException e) {
            throw new TelegramDeliveryException(e);
        }
    }

    private void sendRetryingOnceWhenBrieflyLimited(ActiveBot bot, long chatId, String text) {
        try {
            botApi.sendMessage(bot.token(), chatId, text);
        } catch (TelegramApiException e) {
            var wait = e.retryAfter()
                    .filter(retryAfter -> e.isRateLimited() && retryAfter.compareTo(MAX_RETRY_WAIT) <= 0)
                    .orElseThrow(() -> e);
            pause(wait);
            botApi.sendMessage(bot.token(), chatId, text);
        }
    }

    private static void pause(Duration wait) {
        try {
            Thread.sleep(wait);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TelegramDeliveryException("Interrupted while waiting for the Telegram rate limit");
        }
    }
}
