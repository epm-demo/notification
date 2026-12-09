package com.platform.notification.service.notification;

import com.platform.notification.config.NotificationProperties;
import com.platform.notification.domain.recipient.Channel;
import com.platform.notification.domain.recipient.Recipient;
import com.platform.notification.domain.recipient.RecipientRepository;
import com.platform.notification.logging.LogEvent;
import com.platform.notification.service.channel.ChannelRegistry;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationDispatcher {

    private final NotificationProperties properties;
    private final RecipientRepository recipientRepository;
    private final ChannelRegistry channelRegistry;
    private final NotificationTexts texts;

    public void dispatch(Notification notification) {
        var recipients = resolveRecipients(notification);
        var message = notification.compose(texts);
        recipients.forEach(recipient -> send(notification, recipient, message));
    }

    public boolean dispatchIfRecipientsKnown(Notification notification) {
        try {
            dispatch(notification);
            return true;
        } catch (RecipientNotFoundException e) {
            return false;
        }
    }

    private List<Recipient> resolveRecipients(Notification notification) {
        return properties.channelsFor(notification.kind())
                .stream()
                .map(channel -> findRecipient(notification.clientId(), channel))
                .toList();
    }

    private Recipient findRecipient(UUID clientId, Channel channel) {
        return recipientRepository.find(clientId, channel)
                .orElseThrow(() -> new RecipientNotFoundException(clientId, channel));
    }

    private void send(Notification notification, Recipient recipient, NotificationMessage message) {
        channelRegistry.channelFor(recipient.channel()).send(recipient, message);
        log.atInfo()
                .addKeyValue("event", LogEvent.NOTIFICATION_SENT)
                .addKeyValue("kind", notification.kind())
                .addKeyValue("clientId", notification.clientId())
                .addKeyValue("channel", recipient.channel())
                .log("Notification sent");
    }
}
