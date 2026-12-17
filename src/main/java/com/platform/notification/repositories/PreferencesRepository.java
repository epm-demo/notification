package com.platform.notification.repositories;

import static com.platform.notification.repositories.RecipientItems.PREFERENCES;

import com.platform.notification.config.messaging.AwsProperties;
import com.platform.notification.entities.recipient.NotificationPreferences;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

@Repository
@RequiredArgsConstructor
public class PreferencesRepository {

    private final DynamoDbClient dynamoDb;
    private final AwsProperties awsProperties;

    public NotificationPreferences find(UUID clientId) {
        return RecipientItems.findItem(dynamoDb, awsProperties.recipientsTable(), clientId)
                .flatMap(item -> RecipientItems.attribute(item, PREFERENCES))
                .map(RecipientItems::toPreferences)
                .orElseGet(NotificationPreferences::none);
    }

    public void save(UUID clientId, NotificationPreferences preferences) {
        dynamoDb.updateItem(request -> request
                .tableName(awsProperties.recipientsTable())
                .key(RecipientItems.key(clientId))
                .updateExpression("SET #preferences = :preferences")
                .expressionAttributeNames(Map.of("#preferences", PREFERENCES))
                .expressionAttributeValues(Map.of(":preferences", RecipientItems.fromPreferences(preferences))));
    }
}
