package com.platform.notification.repositories;

import static com.platform.notification.repositories.RecipientItems.EMAIL_CHANNEL;
import static com.platform.notification.repositories.RecipientItems.NAME;
import static com.platform.notification.repositories.RecipientItems.PREFERENCES;
import static com.platform.notification.repositories.RecipientItems.text;

import com.platform.notification.config.messaging.AwsProperties;
import com.platform.notification.entities.recipient.EmailContact;
import com.platform.notification.entities.recipient.NotificationPreferences;
import com.platform.notification.entities.recipient.Recipient;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

@Repository
@RequiredArgsConstructor
public class RecipientRepository {

    private final DynamoDbClient dynamoDb;
    private final AwsProperties awsProperties;

    public void saveClientDetails(UUID clientId, String name, EmailContact email) {
        dynamoDb.updateItem(request -> request
                .tableName(awsProperties.recipientsTable())
                .key(RecipientItems.key(clientId))
                .updateExpression("SET #name = :name, #email = :email")
                .expressionAttributeNames(Map.of("#name", NAME, "#email", EMAIL_CHANNEL))
                .expressionAttributeValues(Map.of(
                        ":name", text(name),
                        ":email", RecipientItems.fromEmailContact(email))));
    }

    public Optional<Recipient> findByClientId(UUID clientId) {
        return RecipientItems.findItem(dynamoDb, awsProperties.recipientsTable(), clientId)
                .filter(item -> item.containsKey(NAME))
                .map(item -> toRecipient(clientId, item));
    }

    private static Recipient toRecipient(UUID clientId, Map<String, AttributeValue> item) {
        var preferences = RecipientItems.attribute(item, PREFERENCES)
                .map(RecipientItems::toPreferences)
                .orElseGet(NotificationPreferences::none);
        return new Recipient(clientId, item.get(NAME).s(), RecipientItems.toContacts(item), preferences);
    }
}
