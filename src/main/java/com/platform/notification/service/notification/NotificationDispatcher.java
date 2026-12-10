package com.platform.notification.service.notification;

import com.platform.notification.entities.recipient.Recipient;
import com.platform.notification.logging.LogEvent;
import com.platform.notification.repositories.RecipientRepository;
import com.platform.notification.service.channel.ChannelRegistry;
import com.platform.notification.service.exceptions.RecipientNotFoundException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationDispatcher {

    private final RecipientRepository recipientRepository;
    private final ChannelRegistry channelRegistry;
    private final NotificationTexts texts;

    public void dispatch(Notification notification) {
        var recipient = findRecipient(notification.clientId());
        send(notification, recipient, notification.compose(texts));
    }

    public boolean dispatchIfRecipientKnown(Notification notification) {
        try {
            dispatch(notification);
            return true;
        } catch (RecipientNotFoundException e) {
            return false;
        }
    }

    private Recipient findRecipient(UUID clientId) {
        return recipientRepository.findByClientId(clientId).orElseThrow(() -> new RecipientNotFoundException(clientId));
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
