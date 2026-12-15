package com.platform.notification.repositories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.notification.config.InboxProperties;
import com.platform.notification.config.messaging.AwsProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.DeleteItemRequest;
import software.amazon.awssdk.services.dynamodb.model.DynamoDbException;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;

@ExtendWith(MockitoExtension.class)
class InboxRepositoryTest {

    private static final String TABLE_NAME = "notification";
    private static final Duration TTL = Duration.ofDays(14);
    private static final UUID EVENT_ID = UUID.fromString("8c4e2a1f-6b3d-4f5e-9a7c-1d2e3f4a5b6c");
    private static final String INBOX_KEY = "event#" + EVENT_ID;

    @Mock
    private DynamoDbClient dynamoDb;

    @Captor
    private ArgumentCaptor<Consumer<PutItemRequest.Builder>> putCaptor;

    @Captor
    private ArgumentCaptor<Consumer<DeleteItemRequest.Builder>> deleteCaptor;

    private InboxRepository repository;

    @BeforeEach
    void setUp() {
        repository = new InboxRepository(dynamoDb, new AwsProperties("queue", TABLE_NAME),
                new InboxProperties(TTL));
    }

    @Test
    void recordIfAbsent_shouldReturnTrue_whenPutSucceeds() {
        var recorded = repository.recordIfAbsent(EVENT_ID, "OrderAccepted");

        assertThat(recorded).isTrue();
    }

    @Test
    void recordIfAbsent_shouldPutInboxKeyIntoNotificationTable_whenCalled() {
        var request = recordAndCapturePut();

        assertThat(request.tableName()).isEqualTo(TABLE_NAME);
        assertThat(request.item())
                .containsEntry("clientId", AttributeValue.fromS(INBOX_KEY))
                .containsEntry("channel", AttributeValue.fromS("INBOX"))
                .containsEntry("eventType", AttributeValue.fromS("OrderAccepted"));
    }

    @Test
    void recordIfAbsent_shouldPutOnlyWhenKeyIsAbsent_whenCalled() {
        var request = recordAndCapturePut();

        assertThat(request.conditionExpression()).isEqualTo("attribute_not_exists(clientId)");
    }

    @Test
    void recordIfAbsent_shouldStoreExpiryAsEpochSecondsTtlAfterReceipt_whenCalled() {
        var before = Instant.now();
        var request = recordAndCapturePut();
        var after = Instant.now();

        var receivedAt = Instant.parse(request.item().get("receivedAt").s());
        var expiresAt = Long.parseLong(request.item().get("expiresAt").n());
        assertThat(receivedAt).isBetween(before, after);
        assertThat(expiresAt).isEqualTo(receivedAt.plus(TTL).getEpochSecond())
                .isBetween(before.plus(TTL).getEpochSecond(), after.plus(TTL).getEpochSecond());
    }

    @Test
    void recordIfAbsent_shouldReturnFalse_whenRecordAlreadyExists() {
        when(dynamoDb.putItem(any(Consumer.class)))
                .thenThrow(ConditionalCheckFailedException.builder().message("exists").build());

        var recorded = repository.recordIfAbsent(EVENT_ID, "OrderAccepted");

        assertThat(recorded).isFalse();
    }

    @Test
    void recordIfAbsent_shouldPropagate_whenDynamoDbFailsOtherwise() {
        var failure = DynamoDbException.builder().message("unavailable").statusCode(500).build();
        when(dynamoDb.putItem(any(Consumer.class))).thenThrow(failure);

        assertThatThrownBy(() -> repository.recordIfAbsent(EVENT_ID, "OrderAccepted")).isSameAs(failure);
    }

    @Test
    void forget_shouldDeleteInboxItemOfThatEvent_whenCalled() {
        repository.forget(EVENT_ID);

        verify(dynamoDb).deleteItem(deleteCaptor.capture());
        var request = build(deleteCaptor.getValue(), DeleteItemRequest.builder()).build();
        assertThat(request.tableName()).isEqualTo(TABLE_NAME);
        assertThat(request.key()).isEqualTo(Map.of(
                "clientId", AttributeValue.fromS(INBOX_KEY),
                "channel", AttributeValue.fromS("INBOX")));
    }

    @Test
    void recordIfAbsent_shouldReject_whenEventIdIsNull() {
        when(dynamoDb.putItem(any(Consumer.class))).thenAnswer(invocation -> {
            build(invocation.<Consumer<PutItemRequest.Builder>>getArgument(0), PutItemRequest.builder());
            return null;
        });

        assertThatThrownBy(() -> repository.recordIfAbsent(null, "OrderAccepted"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("eventId is required");
    }

    @Test
    void forget_shouldReject_whenEventIdIsNull() {
        when(dynamoDb.deleteItem(any(Consumer.class))).thenAnswer(invocation -> {
            build(invocation.<Consumer<DeleteItemRequest.Builder>>getArgument(0), DeleteItemRequest.builder());
            return null;
        });

        assertThatThrownBy(() -> repository.forget(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("eventId is required");
    }

    private PutItemRequest recordAndCapturePut() {
        repository.recordIfAbsent(EVENT_ID, "OrderAccepted");
        verify(dynamoDb).putItem(putCaptor.capture());
        return build(putCaptor.getValue(), PutItemRequest.builder()).build();
    }

    private static <B> B build(Consumer<B> customizer, B builder) {
        customizer.accept(builder);
        return builder;
    }
}
