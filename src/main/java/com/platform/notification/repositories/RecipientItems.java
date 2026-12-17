package com.platform.notification.repositories;

import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.recipient.ChannelContact;
import com.platform.notification.entities.recipient.EmailContact;
import com.platform.notification.entities.recipient.NotificationPreferences;
import com.platform.notification.entities.recipient.TelegramContact;
import com.platform.notification.entities.telegram.LinkStatus;
import com.platform.notification.service.notification.NotificationKind;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

final class RecipientItems {

    static final String CLIENT_ID = "clientId";
    static final String NAME = "name";
    static final String SUBJECT_ID = "subjectId";
    static final String PREFERENCES = "preferences";
    static final String EMAIL_CHANNEL = "emailChannel";
    static final String TELEGRAM_CHANNEL = "telegramChannel";
    static final String STATUS = "status";
    static final String CHAT_ID = "chatId";

    private static final String ADDRESS = "address";
    private static final String CHAT_NAME = "chatName";
    private static final String LINKED_AT = "linkedAt";

    private RecipientItems() {}

    static Map<String, AttributeValue> key(UUID clientId) {
        return Map.of(CLIENT_ID, text(clientId.toString()));
    }

    static Optional<Map<String, AttributeValue>> findItem(DynamoDbClient dynamoDb, String table, UUID clientId) {
        var response = dynamoDb.getItem(request -> request.tableName(table).key(key(clientId)).consistentRead(true));
        return response.hasItem() ? Optional.of(response.item()) : Optional.empty();
    }

    static Map<Channel, ChannelContact> toContacts(Map<String, AttributeValue> item) {
        var contacts = new EnumMap<Channel, ChannelContact>(Channel.class);
        attribute(item, EMAIL_CHANNEL).ifPresent(email -> contacts.put(Channel.EMAIL, toEmailContact(email)));
        attribute(item, TELEGRAM_CHANNEL)
                .ifPresent(telegram -> contacts.put(Channel.TELEGRAM, toTelegramContact(telegram)));
        return contacts;
    }

    static Optional<AttributeValue> attribute(Map<String, AttributeValue> item, String name) {
        return Optional.ofNullable(item.get(name));
    }

    static AttributeValue fromEmailContact(EmailContact contact) {
        return AttributeValue.fromM(Map.of(ADDRESS, text(contact.address())));
    }

    static AttributeValue fromTelegramContact(TelegramContact contact) {
        return AttributeValue.fromM(Map.of(
                CHAT_ID, number(contact.chatId()),
                CHAT_NAME, text(contact.chatName()),
                STATUS, text(contact.status().name()),
                LINKED_AT, text(contact.linkedAt().toString())));
    }

    static TelegramContact toTelegramContact(AttributeValue stored) {
        var contact = stored.m();
        return new TelegramContact(
                Long.parseLong(contact.get(CHAT_ID).n()),
                contact.get(CHAT_NAME).s(),
                LinkStatus.valueOf(contact.get(STATUS).s()),
                Instant.parse(contact.get(LINKED_AT).s()));
    }

    static AttributeValue fromPreferences(NotificationPreferences preferences) {
        return AttributeValue.fromM(preferences.channels()
                .entrySet()
                .stream()
                .collect(Collectors.toMap(entry -> entry.getKey().name(), entry -> text(entry.getValue().name()))));
    }

    static NotificationPreferences toPreferences(AttributeValue stored) {
        var channels = new EnumMap<NotificationKind, Channel>(NotificationKind.class);
        Arrays.stream(NotificationKind.values())
                .filter(kind -> stored.m().containsKey(kind.name()))
                .forEach(kind -> channels.put(kind, Channel.valueOf(stored.m().get(kind.name()).s())));
        return new NotificationPreferences(channels);
    }

    static AttributeValue text(String value) {
        return AttributeValue.fromS(value);
    }

    static AttributeValue number(long value) {
        return AttributeValue.fromN(Long.toString(value));
    }

    private static EmailContact toEmailContact(AttributeValue stored) {
        return new EmailContact(stored.m().get(ADDRESS).s());
    }
}
