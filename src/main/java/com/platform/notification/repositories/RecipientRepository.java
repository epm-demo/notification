package com.platform.notification.repositories;

import static com.platform.notification.repositories.NotificationTable.ADDRESS;
import static com.platform.notification.repositories.NotificationTable.CHANNEL;
import static com.platform.notification.repositories.NotificationTable.CLIENT_ID;
import static com.platform.notification.repositories.NotificationTable.NAME;

import com.platform.notification.config.messaging.AwsProperties;
import com.platform.notification.entities.recipient.Channel;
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

    public void save(Recipient recipient) {
        dynamoDb.putItem(request -> request
                .tableName(awsProperties.tableName())
                .item(Map.of(
                        CLIENT_ID, text(recipient.clientId().toString()),
                        CHANNEL, text(recipient.channel().name()),
                        ADDRESS, text(recipient.address()),
                        NAME, text(recipient.name()))));
    }

    public Optional<Recipient> findByClientId(UUID clientId) {
        var response = dynamoDb.query(request -> request
                .tableName(awsProperties.tableName())
                .consistentRead(true)
                .keyConditionExpression("%s = :clientId".formatted(CLIENT_ID))
                .expressionAttributeValues(Map.of(":clientId", text(clientId.toString())))
                .limit(1));
        return response.items().stream().findFirst().map(RecipientRepository::toRecipient);
    }

    private static Recipient toRecipient(Map<String, AttributeValue> item) {
        return new Recipient(
                UUID.fromString(item.get(CLIENT_ID).s()),
                Channel.valueOf(item.get(CHANNEL).s()),
                item.get(ADDRESS).s(),
                item.get(NAME).s());
    }

    private static AttributeValue text(String value) {
        return AttributeValue.fromS(value);
    }
}
