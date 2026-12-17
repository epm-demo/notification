package com.platform.notification.repositories;

import static com.platform.notification.repositories.RecipientItems.CLIENT_ID;
import static com.platform.notification.repositories.RecipientItems.SUBJECT_ID;
import static com.platform.notification.repositories.RecipientItems.text;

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

    static final String BY_SUBJECT_INDEX = "by-subject";

    private static final Map<String, String> SUBJECT_NAME = Map.of("#subject", SUBJECT_ID);

    private final DynamoDbClient dynamoDb;
    private final AwsProperties awsProperties;

    public void save(String subjectId, UUID clientId) {
        dynamoDb.updateItem(request -> request
                .tableName(awsProperties.recipientsTable())
                .key(RecipientItems.key(clientId))
                .updateExpression("SET #subject = :subject")
                .expressionAttributeNames(SUBJECT_NAME)
                .expressionAttributeValues(Map.of(":subject", text(subjectId))));
    }

    public List<UUID> findClientIds(String subjectId) {
        return dynamoDb.query(request -> request
                .tableName(awsProperties.recipientsTable())
                .indexName(BY_SUBJECT_INDEX)
                .keyConditionExpression("#subject = :subject")
                .expressionAttributeNames(SUBJECT_NAME)
                .expressionAttributeValues(Map.of(":subject", text(subjectId))))
                .items()
                .stream()
                .map(item -> UUID.fromString(item.get(CLIENT_ID).s()))
                .toList();
    }
}
