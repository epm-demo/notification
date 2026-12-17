package com.platform.notification.repositories;

import static com.platform.notification.repositories.RecipientItems.CHAT_ID;
import static com.platform.notification.repositories.RecipientItems.STATUS;
import static com.platform.notification.repositories.RecipientItems.TELEGRAM_CHANNEL;
import static com.platform.notification.repositories.RecipientItems.number;
import static com.platform.notification.repositories.RecipientItems.text;

import com.platform.notification.config.messaging.AwsProperties;
import com.platform.notification.entities.recipient.TelegramContact;
import com.platform.notification.entities.telegram.LinkStatus;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;

@Repository
@RequiredArgsConstructor
public class TelegramLinkRepository {

    private static final Map<String, String> TELEGRAM_NAME = Map.of("#telegram", TELEGRAM_CHANNEL);

    private final DynamoDbClient dynamoDb;
    private final AwsProperties awsProperties;

    public Optional<TelegramContact> find(UUID clientId) {
        return RecipientItems.findItem(dynamoDb, awsProperties.recipientsTable(), clientId)
                .flatMap(item -> RecipientItems.attribute(item, TELEGRAM_CHANNEL))
                .map(RecipientItems::toTelegramContact);
    }

    public void save(UUID clientId, TelegramContact contact) {
        dynamoDb.updateItem(request -> request
                .tableName(awsProperties.recipientsTable())
                .key(RecipientItems.key(clientId))
                .updateExpression("SET #telegram = :telegram")
                .expressionAttributeNames(TELEGRAM_NAME)
                .expressionAttributeValues(Map.of(":telegram", RecipientItems.fromTelegramContact(contact))));
    }

    public boolean delete(UUID clientId) {
        try {
            dynamoDb.updateItem(request -> request
                    .tableName(awsProperties.recipientsTable())
                    .key(RecipientItems.key(clientId))
                    .updateExpression("REMOVE #telegram")
                    .conditionExpression("attribute_exists(#telegram)")
                    .expressionAttributeNames(TELEGRAM_NAME));
            return true;
        } catch (ConditionalCheckFailedException noChatLinked) {
            return false;
        }
    }

    public boolean markBlocked(UUID clientId, long chatId) {
        try {
            dynamoDb.updateItem(request -> request
                    .tableName(awsProperties.recipientsTable())
                    .key(RecipientItems.key(clientId))
                    .updateExpression("SET #telegram.#status = :blocked")
                    .conditionExpression("#telegram.#chatId = :chatId AND #telegram.#status = :linked")
                    .expressionAttributeNames(Map.of("#telegram", TELEGRAM_CHANNEL, "#status", STATUS,
                            "#chatId", CHAT_ID))
                    .expressionAttributeValues(Map.of(
                            ":blocked", text(LinkStatus.BLOCKED.name()),
                            ":linked", text(LinkStatus.LINKED.name()),
                            ":chatId", number(chatId))));
            return true;
        } catch (ConditionalCheckFailedException chatNoLongerLinked) {
            return false;
        }
    }
}
