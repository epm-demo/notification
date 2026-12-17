package com.platform.notification.repositories;

import com.platform.notification.config.InboxProperties;
import com.platform.notification.config.messaging.AwsProperties;
import java.time.Clock;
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

    private static final String EVENT_ID = "eventId";
    private static final String EVENT_TYPE = "eventType";
    private static final String RECEIVED_AT = "receivedAt";
    private static final String EXPIRES_AT = "expiresAt";

    private final DynamoDbClient dynamoDb;
    private final AwsProperties awsProperties;
    private final InboxProperties inboxProperties;
    private final Clock clock;

    public boolean recordIfAbsent(UUID eventId, String eventType) {
        var receivedAt = clock.instant();
        var expiresAt = receivedAt.plus(inboxProperties.ttl());
        try {
            dynamoDb.putItem(request -> request
                    .tableName(awsProperties.inboxTable())
                    .item(Map.of(
                            EVENT_ID, eventKey(eventId),
                            EVENT_TYPE, AttributeValue.fromS(eventType),
                            RECEIVED_AT, AttributeValue.fromS(receivedAt.toString()),
                            EXPIRES_AT, AttributeValue.fromN(Long.toString(expiresAt.getEpochSecond()))))
                    .conditionExpression("attribute_not_exists(%s)".formatted(EVENT_ID)));
            return true;
        } catch (ConditionalCheckFailedException e) {
            return false;
        }
    }

    public void forget(UUID eventId) {
        dynamoDb.deleteItem(request -> request
                .tableName(awsProperties.inboxTable())
                .key(Map.of(EVENT_ID, eventKey(eventId))));
    }

    private static AttributeValue eventKey(UUID eventId) {
        if (eventId == null) {
            throw new IllegalArgumentException("eventId is required to build an inbox key");
        }
        return AttributeValue.fromS(eventId.toString());
    }
}
