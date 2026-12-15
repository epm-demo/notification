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
import software.amazon.awssdk.services.dynamodb.model.ScalarAttributeType;
import software.amazon.awssdk.services.sesv2.SesV2Client;

public final class AwsFixture {

    public static final String TABLE_NAME = "notification";
    public static final String SENDER_ADDRESS = "no-reply@notification.local";

    private static final String CLIENT_ID = "clientId";
    private static final String CHANNEL = "channel";
    private static final String ADDRESS = "address";
    private static final String NAME = "name";
    private static final String INBOX_KEY_PREFIX = "event#";
    private static final String INBOX_CHANNEL = "INBOX";

    private static final AwsFixture INSTANCE = new AwsFixture();

    private final DynamoDbClient dynamoDbClient;
    private final SesV2Client sesClient;

    public record Recipient(String clientId, String channel, String address, String name) {}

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
        createTable();
        sesClient.createEmailIdentity(request -> request.emailIdentity(SENDER_ADDRESS));
    }

    public static AwsFixture instance() {
        return INSTANCE;
    }

    public void putRecipient(Recipient recipient) {
        dynamoDbClient.putItem(request -> request
                .tableName(TABLE_NAME)
                .item(Map.of(
                        CLIENT_ID, string(recipient.clientId()),
                        CHANNEL, string(recipient.channel()),
                        ADDRESS, string(recipient.address()),
                        NAME, string(recipient.name()))));
    }

    public Optional<Recipient> findRecipient(String clientId, String channel) {
        var response = dynamoDbClient.getItem(request -> request
                .tableName(TABLE_NAME)
                .consistentRead(true)
                .key(Map.of(CLIENT_ID, string(clientId), CHANNEL, string(channel))));
        if (!response.hasItem()) {
            return Optional.empty();
        }
        var item = response.item();
        return Optional.of(new Recipient(
                item.get(CLIENT_ID).s(), item.get(CHANNEL).s(), item.get(ADDRESS).s(), item.get(NAME).s()));
    }

    public Optional<Map<String, AttributeValue>> findInboxItem(UUID eventId) {
        var response = dynamoDbClient.getItem(request -> request
                .tableName(TABLE_NAME)
                .consistentRead(true)
                .key(Map.of(CLIENT_ID, string(INBOX_KEY_PREFIX + eventId), CHANNEL, string(INBOX_CHANNEL))));
        return response.hasItem() ? Optional.of(response.item()) : Optional.empty();
    }

    private void createTable() {
        dynamoDbClient.createTable(request -> request
                .tableName(TABLE_NAME)
                .attributeDefinitions(
                        attribute -> attribute.attributeName(CLIENT_ID).attributeType(ScalarAttributeType.S),
                        attribute -> attribute.attributeName(CHANNEL).attributeType(ScalarAttributeType.S))
                .keySchema(
                        key -> key.attributeName(CLIENT_ID).keyType(KeyType.HASH),
                        key -> key.attributeName(CHANNEL).keyType(KeyType.RANGE))
                .billingMode(BillingMode.PAY_PER_REQUEST));
    }

    private static AttributeValue string(String value) {
        return AttributeValue.builder().s(value).build();
    }
}
