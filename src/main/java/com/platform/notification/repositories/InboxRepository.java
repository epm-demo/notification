package com.platform.notification.repositories;

import static com.platform.notification.repositories.NotificationTable.CHANNEL;
import static com.platform.notification.repositories.NotificationTable.CLIENT_ID;
import static com.platform.notification.repositories.NotificationTable.EVENT_TYPE;
import static com.platform.notification.repositories.NotificationTable.EXPIRES_AT;
import static com.platform.notification.repositories.NotificationTable.RECEIVED_AT;

import com.platform.notification.config.InboxProperties;
import com.platform.notification.config.messaging.AwsProperties;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;

@Repository
@RequiredArgsConstructor
public class InboxRepository {

    private static final String INBOX_CHANNEL = "INBOX";
    private static final String KEY_PREFIX = "event#";

    private final DynamoDbClient dynamoDb;
    private final AwsProperties awsProperties;
    private final InboxProperties inboxProperties;

    public boolean recordIfAbsent(UUID eventId, String eventType) {
        var receivedAt = Instant.now();
        var expiresAt = receivedAt.plus(inboxProperties.ttl());
        try {
            dynamoDb.putItem(request -> request
                    .tableName(awsProperties.tableName())
                    .item(Map.of(
                            CLIENT_ID, text(inboxKey(eventId)),
                            CHANNEL, text(INBOX_CHANNEL),
                            EVENT_TYPE, text(eventType),
                            RECEIVED_AT, text(receivedAt.toString()),
                            EXPIRES_AT, number(expiresAt.getEpochSecond())))
                    .conditionExpression("attribute_not_exists(%s)".formatted(CLIENT_ID)));
            return true;
        } catch (ConditionalCheckFailedException e) {
            return false;
        }
    }

    public void forget(UUID eventId) {
        dynamoDb.deleteItem(request -> request
                .tableName(awsProperties.tableName())
                .key(Map.of(CLIENT_ID, text(inboxKey(eventId)), CHANNEL, text(INBOX_CHANNEL))));
    }

    private static String inboxKey(UUID eventId) {
        if (eventId == null) {
            throw new IllegalArgumentException("eventId is required to build an inbox key");
        }
        return KEY_PREFIX + eventId;
    }

    private static AttributeValue text(String value) {
        return AttributeValue.fromS(value);
    }

    private static AttributeValue number(long value) {
        return AttributeValue.fromN(Long.toString(value));
    }
}
