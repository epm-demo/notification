package com.platform.notification.repositories;

import static com.platform.notification.repositories.NotificationTable.CHANNEL;
import static com.platform.notification.repositories.NotificationTable.CLIENT_ID;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

final class TableItems {

    static final Map<String, String> KEY_NAMES = Map.of("#pk", CLIENT_ID, "#sk", CHANNEL);

    private TableItems() {}

    static Map<String, AttributeValue> key(String partition, String sort) {
        return Map.of(CLIENT_ID, text(partition), CHANNEL, text(sort));
    }

    static Optional<Map<String, AttributeValue>> findItem(DynamoDbClient dynamoDb, String table, String partition,
            String sort) {
        return dynamoDb.query(request -> request
                .tableName(table)
                .consistentRead(true)
                .keyConditionExpression("#pk = :pk AND #sk = :sk")
                .expressionAttributeNames(KEY_NAMES)
                .expressionAttributeValues(Map.of(":pk", text(partition), ":sk", text(sort))))
                .items()
                .stream()
                .findFirst();
    }

    static List<Map<String, AttributeValue>> findItemsWithSortPrefix(DynamoDbClient dynamoDb, String table,
            String partition, String sortPrefix) {
        return dynamoDb.query(request -> request
                .tableName(table)
                .consistentRead(true)
                .keyConditionExpression("#pk = :pk AND begins_with(#sk, :prefix)")
                .expressionAttributeNames(KEY_NAMES)
                .expressionAttributeValues(Map.of(":pk", text(partition), ":prefix", text(sortPrefix))))
                .items();
    }

    static AttributeValue text(String value) {
        return AttributeValue.fromS(value);
    }

    static AttributeValue number(long value) {
        return AttributeValue.fromN(Long.toString(value));
    }
}
