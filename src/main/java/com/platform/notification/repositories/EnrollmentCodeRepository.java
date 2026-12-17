package com.platform.notification.repositories;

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

    private static final String CODE_HASH = "codeHash";
    private static final String CLIENT_ID = "clientId";
    private static final String EXPIRES_AT = "expiresAt";

    private final DynamoDbClient dynamoDb;
    private final AwsProperties awsProperties;

    public void save(UUID clientId, String codeHash, Instant expiresAt) {
        dynamoDb.putItem(request -> request
                .tableName(awsProperties.telegramCodesTable())
                .item(Map.of(
                        CODE_HASH, AttributeValue.fromS(codeHash),
                        CLIENT_ID, AttributeValue.fromS(clientId.toString()),
                        EXPIRES_AT, AttributeValue.fromN(Long.toString(expiresAt.getEpochSecond())))));
    }

    public Optional<UUID> consume(String codeHash, Instant now) {
        try {
            var deleted = dynamoDb.deleteItem(request -> request
                    .tableName(awsProperties.telegramCodesTable())
                    .key(Map.of(CODE_HASH, AttributeValue.fromS(codeHash)))
                    .conditionExpression("attribute_exists(#codeHash)")
                    .expressionAttributeNames(Map.of("#codeHash", CODE_HASH))
                    .returnValues(ReturnValue.ALL_OLD));
            return Optional.of(deleted.attributes())
                    .filter(code -> isLive(code, now))
                    .map(code -> UUID.fromString(code.get(CLIENT_ID).s()));
        } catch (ConditionalCheckFailedException unknownOrUsed) {
            return Optional.empty();
        }
    }

    private static boolean isLive(Map<String, AttributeValue> code, Instant now) {
        return Long.parseLong(code.get(EXPIRES_AT).n()) > now.getEpochSecond();
    }
}
