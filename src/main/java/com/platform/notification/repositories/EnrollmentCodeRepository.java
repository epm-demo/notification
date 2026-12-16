package com.platform.notification.repositories;

import static com.platform.notification.repositories.NotificationTable.CHANNEL;
import static com.platform.notification.repositories.NotificationTable.CLIENT_ID;
import static com.platform.notification.repositories.NotificationTable.CODE_HASH;
import static com.platform.notification.repositories.NotificationTable.EXPIRES_AT;
import static com.platform.notification.repositories.NotificationTable.OWNER_CLIENT_ID;
import static com.platform.notification.repositories.TableItems.key;
import static com.platform.notification.repositories.TableItems.number;
import static com.platform.notification.repositories.TableItems.text;

import com.platform.notification.config.messaging.AwsProperties;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.ReturnValue;

@Repository
@RequiredArgsConstructor
public class EnrollmentCodeRepository {

    private static final String CODE_PREFIX = "tgcode#";
    private static final String CODE = "CODE";

    private final DynamoDbClient dynamoDb;
    private final AwsProperties awsProperties;

    public void replace(UUID clientId, String codeHash, Instant expiresAt) {
        findLiveCodeHash(clientId).ifPresent(this::deleteCode);
        var expiresAtSeconds = number(expiresAt.getEpochSecond());
        put(Map.of(
                CLIENT_ID, text(CODE_PREFIX + codeHash),
                CHANNEL, text(CODE),
                OWNER_CLIENT_ID, text(clientId.toString()),
                EXPIRES_AT, expiresAtSeconds));
        put(Map.of(
                CLIENT_ID, text(clientId.toString()),
                CHANNEL, text(CODE),
                CODE_HASH, text(codeHash),
                EXPIRES_AT, expiresAtSeconds));
    }

    public Optional<UUID> consume(String codeHash, Instant now) {
        try {
            var deleted = dynamoDb.deleteItem(request -> request
                    .tableName(awsProperties.tableName())
                    .key(key(CODE_PREFIX + codeHash, CODE))
                    .conditionExpression("#expiresAt > :now")
                    .expressionAttributeNames(Map.of("#expiresAt", EXPIRES_AT))
                    .expressionAttributeValues(Map.of(":now", number(now.getEpochSecond())))
                    .returnValues(ReturnValue.ALL_OLD));
            return Optional.of(UUID.fromString(deleted.attributes().get(OWNER_CLIENT_ID).s()));
        } catch (ConditionalCheckFailedException missingUsedOrExpired) {
            return Optional.empty();
        }
    }

    private Optional<String> findLiveCodeHash(UUID clientId) {
        return TableItems.findItem(dynamoDb, awsProperties.tableName(), clientId.toString(), CODE)
                .map(item -> item.get(CODE_HASH).s());
    }

    private void deleteCode(String codeHash) {
        dynamoDb.deleteItem(request -> request
                .tableName(awsProperties.tableName())
                .key(key(CODE_PREFIX + codeHash, CODE)));
    }

    private void put(Map<String, AttributeValue> item) {
        dynamoDb.putItem(request -> request.tableName(awsProperties.tableName()).item(item));
    }
}
