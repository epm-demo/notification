package com.platform.notification.repositories;

import static com.platform.notification.repositories.NotificationTable.CHANNEL;
import static com.platform.notification.repositories.NotificationTable.CLIENT_ID;
import static com.platform.notification.repositories.NotificationTable.OWNER_CLIENT_ID;
import static com.platform.notification.repositories.TableItems.text;

import com.platform.notification.config.messaging.AwsProperties;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

@Repository
@RequiredArgsConstructor
public class LoginLinkRepository {

    private static final String SUBJECT_PREFIX = "subject#";
    private static final String CLIENT_PREFIX = "client#";

    private final DynamoDbClient dynamoDb;
    private final AwsProperties awsProperties;

    public void save(String subjectId, UUID clientId) {
        dynamoDb.putItem(request -> request
                .tableName(awsProperties.tableName())
                .item(Map.of(
                        CLIENT_ID, text(SUBJECT_PREFIX + subjectId),
                        CHANNEL, text(CLIENT_PREFIX + clientId),
                        OWNER_CLIENT_ID, text(clientId.toString()))));
    }

    public List<UUID> findClientIds(String subjectId) {
        return TableItems
                .findItemsWithSortPrefix(dynamoDb, awsProperties.tableName(), SUBJECT_PREFIX + subjectId, CLIENT_PREFIX)
                .stream()
                .map(item -> UUID.fromString(item.get(OWNER_CLIENT_ID).s()))
                .toList();
    }
}
