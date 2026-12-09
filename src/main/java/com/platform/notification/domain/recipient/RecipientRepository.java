package com.platform.notification.domain.recipient;

import static com.platform.notification.domain.NotificationTable.ADDRESS;
import static com.platform.notification.domain.NotificationTable.CHANNEL;
import static com.platform.notification.domain.NotificationTable.CLIENT_ID;
import static com.platform.notification.domain.NotificationTable.NAME;

import com.platform.notification.config.AwsProperties;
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

    public Optional<Recipient> find(UUID clientId, Channel channel) {
        var response = dynamoDb.getItem(request -> request
                .tableName(awsProperties.tableName())
                .consistentRead(true)
                .key(Map.of(
                        CLIENT_ID, text(clientId.toString()),
                        CHANNEL, text(channel.name()))));
        return response.hasItem() ? Optional.of(toRecipient(response.item())) : Optional.empty();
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
