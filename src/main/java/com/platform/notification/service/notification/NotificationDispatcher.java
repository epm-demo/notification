package com.platform.notification.service.notification;

import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.recipient.ChannelContact;
import com.platform.notification.entities.recipient.Recipient;
import com.platform.notification.logging.LogEvent;
import com.platform.notification.repositories.InboxRepository;
import com.platform.notification.repositories.RecipientRepository;
import com.platform.notification.service.channel.ChannelRegistry;
import com.platform.notification.service.exceptions.MissingContactException;
import com.platform.notification.service.exceptions.RecipientNotFoundException;
import com.platform.notification.service.payload.EventReference;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationDispatcher {

    private final RecipientRepository recipientRepository;
    private final InboxRepository inboxRepository;
    private final ChannelRegistry channelRegistry;
    private final NotificationTexts texts;

    public void dispatch(Notification notification, EventReference event) {
        var recipient = findRecipient(notification.clientId());
        if (inboxRepository.recordIfAbsent(event.eventId(), event.eventType())) {
            sendOrForget(notification, recipient, event);
        } else {
            logDuplicate(event);
        }
    }

    public boolean dispatchIfRecipientKnown(Notification notification, EventReference event) {
        try {
            dispatch(notification, event);
            return true;
        } catch (RecipientNotFoundException e) {
            return false;
        }
    }

    private Recipient findRecipient(UUID clientId) {
        return recipientRepository.findByClientId(clientId).orElseThrow(() -> new RecipientNotFoundException(clientId));
    }

    private void sendOrForget(Notification notification, Recipient recipient, EventReference event) {
        try {
            send(notification, recipient, event);
        } catch (RuntimeException | Error e) {
            forgetAfterFailure(event, e);
            throw e;
        }
    }

    private void forgetAfterFailure(EventReference event, Throwable failure) {
        try {
            inboxRepository.forget(event.eventId());
        } catch (RuntimeException forgetFailure) {
            log.atError()
                    .addKeyValue("event", LogEvent.INBOX_FORGET_FAILED)
                    .addKeyValue("eventId", event.eventId())
                    .addKeyValue("eventType", event.eventType())
                    .setCause(forgetFailure)
                    .log("Inbox record could not be removed after a failed send");
            failure.addSuppressed(forgetFailure);
        }
    }

    private void send(Notification notification, Recipient recipient, EventReference event) {
        var channel = recipient.preferredChannel(notification.kind());
        var contact = recipient.contactFor(channel)
                .orElseThrow(() -> new MissingContactException(recipient.clientId(), channel));
        if (contact.isDeliverable()) {
            deliver(notification, recipient, event, channel, contact);
        } else {
            logUndeliverable(notification, event, channel);
        }
    }

    private void deliver(Notification notification, Recipient recipient, EventReference event, Channel channel,
            ChannelContact contact) {
        channelRegistry.channelFor(channel).send(recipient.clientId(), contact, notification.compose(texts), event);
        log.atInfo()
                .addKeyValue("event", LogEvent.NOTIFICATION_SENT)
                .addKeyValue("eventId", event.eventId())
                .addKeyValue("kind", notification.kind())
                .addKeyValue("clientId", notification.clientId())
                .addKeyValue("channel", channel)
                .log("Notification sent");
    }

    private static void logUndeliverable(Notification notification, EventReference event, Channel channel) {
        log.atWarn()
                .addKeyValue("event", LogEvent.NOTIFICATION_SKIPPED_UNDELIVERABLE_CONTACT)
                .addKeyValue("eventId", event.eventId())
                .addKeyValue("kind", notification.kind())
                .addKeyValue("clientId", notification.clientId())
                .addKeyValue("channel", channel)
                .log("Notification skipped, the contact cannot be delivered to");
    }

    private static void logDuplicate(EventReference event) {
        log.atInfo()
                .addKeyValue("event", LogEvent.EVENT_DUPLICATE_SKIPPED)
                .addKeyValue("eventId", event.eventId())
                .addKeyValue("eventType", event.eventType())
                .log("Event was already handled, no notification sent");
    }
}
