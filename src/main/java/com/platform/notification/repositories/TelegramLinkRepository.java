package com.platform.notification.repositories;

import static com.platform.notification.repositories.NotificationTable.ADDRESS;
import static com.platform.notification.repositories.NotificationTable.CHANNEL;
import static com.platform.notification.repositories.NotificationTable.CHAT_NAME;
import static com.platform.notification.repositories.NotificationTable.CLIENT_ID;
import static com.platform.notification.repositories.NotificationTable.LINKED_AT;
import static com.platform.notification.repositories.NotificationTable.OWNER_CLIENT_ID;
import static com.platform.notification.repositories.NotificationTable.STATUS;
import static com.platform.notification.repositories.TableItems.key;
import static com.platform.notification.repositories.TableItems.text;

import com.platform.notification.config.messaging.AwsProperties;
import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.telegram.ChatOwner;
import com.platform.notification.entities.telegram.LinkStatus;
import com.platform.notification.entities.telegram.TelegramLink;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;

@Repository
@RequiredArgsConstructor
public class TelegramLinkRepository {

    private static final String CLIENT_LINK = Channel.TELEGRAM.name();
    private static final String CHAT_PREFIX = "tgchat#";
    private static final String CHAT_LINK = "LINK";

    private final DynamoDbClient dynamoDb;
    private final AwsProperties awsProperties;

    public Optional<TelegramLink> find(UUID clientId) {
        return TableItems.findItem(dynamoDb, awsProperties.tableName(), clientId.toString(), CLIENT_LINK)
                .map(TelegramLinkRepository::toLink);
    }

    public Optional<ChatOwner> findChatOwner(long chatId) {
        return TableItems.findItem(dynamoDb, awsProperties.tableName(), chatKey(chatId), CHAT_LINK)
                .map(item -> new ChatOwner(
                        UUID.fromString(item.get(OWNER_CLIENT_ID).s()),
                        Instant.parse(item.get(LINKED_AT).s())));
    }

    public void save(TelegramLink link) {
        saveClientItem(link);
        dynamoDb.putItem(request -> request
                .tableName(awsProperties.tableName())
                .item(Map.of(
                        CLIENT_ID, text(chatKey(link.chatId())),
                        CHANNEL, text(CHAT_LINK),
                        OWNER_CLIENT_ID, text(link.clientId().toString()),
                        LINKED_AT, text(link.linkedAt().toString()))));
    }

    public void saveClientItem(TelegramLink link) {
        dynamoDb.putItem(request -> request
                .tableName(awsProperties.tableName())
                .item(Map.of(
                        CLIENT_ID, text(link.clientId().toString()),
                        CHANNEL, text(CLIENT_LINK),
                        ADDRESS, text(Long.toString(link.chatId())),
                        CHAT_NAME, text(link.chatName()),
                        STATUS, text(link.status().name()),
                        LINKED_AT, text(link.linkedAt().toString()))));
    }

    public void deleteClientItem(UUID clientId) {
        dynamoDb.deleteItem(request -> request
                .tableName(awsProperties.tableName())
                .key(key(clientId.toString(), CLIENT_LINK)));
    }

    public boolean delete(TelegramLink link) {
        deleteClientItem(link.clientId());
        return deleteChatItemOwnedBy(link.chatId(), link.clientId());
    }

    private boolean deleteChatItemOwnedBy(long chatId, UUID clientId) {
        try {
            dynamoDb.deleteItem(request -> request
                    .tableName(awsProperties.tableName())
                    .key(key(chatKey(chatId), CHAT_LINK))
                    .conditionExpression("#owner = :owner")
                    .expressionAttributeNames(Map.of("#owner", OWNER_CLIENT_ID))
                    .expressionAttributeValues(Map.of(":owner", text(clientId.toString()))));
            return true;
        } catch (ConditionalCheckFailedException chatNowLinkedToAnotherClient) {
            return false;
        }
    }

    private static String chatKey(long chatId) {
        return CHAT_PREFIX + chatId;
    }

    private static TelegramLink toLink(Map<String, AttributeValue> item) {
        return new TelegramLink(
                UUID.fromString(item.get(CLIENT_ID).s()),
                Long.parseLong(item.get(ADDRESS).s()),
                item.get(CHAT_NAME).s(),
                LinkStatus.valueOf(item.get(STATUS).s()),
                Instant.parse(item.get(LINKED_AT).s()));
    }
}
