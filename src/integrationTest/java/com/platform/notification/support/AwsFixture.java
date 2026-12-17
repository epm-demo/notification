package com.platform.notification.support;

import java.net.URI;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.BillingMode;
import software.amazon.awssdk.services.dynamodb.model.KeyType;
import software.amazon.awssdk.services.dynamodb.model.ProjectionType;
import software.amazon.awssdk.services.dynamodb.model.ScalarAttributeType;
import software.amazon.awssdk.services.sesv2.SesV2Client;

public final class AwsFixture {

    public static final String RECIPIENTS_TABLE = "notification-recipients";
    public static final String TELEGRAM_CODES_TABLE = "notification-telegram-codes";
    public static final String INBOX_TABLE = "notification-inbox";
    public static final String SENDER_ADDRESS = "no-reply@notification.local";

    private static final String CLIENT_ID = "clientId";
    private static final String SUBJECT_ID = "subjectId";
    private static final String NAME = "name";
    private static final String EMAIL_CHANNEL = "emailChannel";
    private static final String ADDRESS = "address";
    private static final String EVENT_ID = "eventId";

    private static final AwsFixture INSTANCE = new AwsFixture();

    private final DynamoDbClient dynamoDbClient;
    private final SesV2Client sesClient;

    public record EmailRecipient(String clientId, String address, String name) {}

    private AwsFixture() {
        var endpoint = URI.create(TestContainers.motoEndpoint());
        var credentials = StaticCredentialsProvider.create(
                AwsBasicCredentials.create(TestContainers.AWS_ACCESS_KEY, TestContainers.AWS_SECRET_KEY));
        var region = Region.of(TestContainers.AWS_REGION);
        dynamoDbClient = DynamoDbClient.builder()
                .endpointOverride(endpoint)
                .region(region)
                .credentialsProvider(credentials)
                .build();
        sesClient = SesV2Client.builder()
                .endpointOverride(endpoint)
                .region(region)
                .credentialsProvider(credentials)
                .build();
        createRecipientsTable();
        createTable(TELEGRAM_CODES_TABLE, "codeHash");
        createTable(INBOX_TABLE, EVENT_ID);
        sesClient.createEmailIdentity(request -> request.emailIdentity(SENDER_ADDRESS));
    }

    public static AwsFixture instance() {
        return INSTANCE;
    }

    public void putRecipient(EmailRecipient recipient) {
        dynamoDbClient.updateItem(request -> request
                .tableName(RECIPIENTS_TABLE)
                .key(Map.of(CLIENT_ID, string(recipient.clientId())))
                .updateExpression("SET #name = :name, #email = :email")
                .expressionAttributeNames(Map.of("#name", NAME, "#email", EMAIL_CHANNEL))
                .expressionAttributeValues(Map.of(
                        ":name", string(recipient.name()),
                        ":email", AttributeValue.fromM(Map.of(ADDRESS, string(recipient.address()))))));
    }

    public Optional<EmailRecipient> findRecipient(String clientId) {
        return findItem(RECIPIENTS_TABLE, Map.of(CLIENT_ID, string(clientId)))
                .filter(item -> item.containsKey(NAME))
                .map(item -> new EmailRecipient(
                        clientId, item.get(EMAIL_CHANNEL).m().get(ADDRESS).s(), item.get(NAME).s()));
    }

    public Optional<Map<String, AttributeValue>> findInboxItem(UUID eventId) {
        return findItem(INBOX_TABLE, Map.of(EVENT_ID, string(eventId.toString())));
    }

    private Optional<Map<String, AttributeValue>> findItem(String table, Map<String, AttributeValue> key) {
        var response = dynamoDbClient.getItem(request -> request.tableName(table).consistentRead(true).key(key));
        return response.hasItem() ? Optional.of(response.item()) : Optional.empty();
    }

    private void createRecipientsTable() {
        dynamoDbClient.createTable(request -> request
                .tableName(RECIPIENTS_TABLE)
                .attributeDefinitions(
                        attribute -> attribute.attributeName(CLIENT_ID).attributeType(ScalarAttributeType.S),
                        attribute -> attribute.attributeName(SUBJECT_ID).attributeType(ScalarAttributeType.S))
                .keySchema(key -> key.attributeName(CLIENT_ID).keyType(KeyType.HASH))
                .globalSecondaryIndexes(index -> index
                        .indexName("by-subject")
                        .keySchema(key -> key.attributeName(SUBJECT_ID).keyType(KeyType.HASH))
                        .projection(projection -> projection.projectionType(ProjectionType.KEYS_ONLY)))
                .billingMode(BillingMode.PAY_PER_REQUEST));
    }

    private void createTable(String table, String partitionKey) {
        dynamoDbClient.createTable(request -> request
                .tableName(table)
                .attributeDefinitions(
                        attribute -> attribute.attributeName(partitionKey).attributeType(ScalarAttributeType.S))
                .keySchema(key -> key.attributeName(partitionKey).keyType(KeyType.HASH))
                .billingMode(BillingMode.PAY_PER_REQUEST));
    }

    private static AttributeValue string(String value) {
        return AttributeValue.builder().s(value).build();
    }
}
