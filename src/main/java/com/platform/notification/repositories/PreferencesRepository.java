package com.platform.notification.repositories;

import static com.platform.notification.repositories.NotificationTable.CHANNEL;
import static com.platform.notification.repositories.NotificationTable.CHANNELS;
import static com.platform.notification.repositories.NotificationTable.CLIENT_ID;
import static com.platform.notification.repositories.NotificationTable.UPDATED_AT;
import static com.platform.notification.repositories.TableItems.text;

import com.platform.notification.config.messaging.AwsProperties;
import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.service.notification.NotificationKind;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

@Repository
@RequiredArgsConstructor
public class PreferencesRepository {

    private static final String PREFERENCES = "PREFERENCES";

    private final DynamoDbClient dynamoDb;
    private final AwsProperties awsProperties;

    public Map<NotificationKind, Channel> find(UUID clientId) {
        return TableItems.findItem(dynamoDb, awsProperties.tableName(), clientId.toString(), PREFERENCES)
                .map(item -> toChannels(item.get(CHANNELS).m()))
                .orElseGet(() -> new EnumMap<>(NotificationKind.class));
    }

    public void save(UUID clientId, Map<NotificationKind, Channel> channels, Instant updatedAt) {
        var stored = channels.entrySet()
                .stream()
                .collect(Collectors.toMap(entry -> entry.getKey().name(), entry -> text(entry.getValue().name())));
        dynamoDb.putItem(request -> request
                .tableName(awsProperties.tableName())
                .item(Map.of(
                        CLIENT_ID, text(clientId.toString()),
                        CHANNEL, text(PREFERENCES),
                        CHANNELS, AttributeValue.fromM(stored),
                        UPDATED_AT, text(updatedAt.toString()))));
    }

    private static Map<NotificationKind, Channel> toChannels(Map<String, AttributeValue> stored) {
        var channels = new EnumMap<NotificationKind, Channel>(NotificationKind.class);
        Arrays.stream(NotificationKind.values())
                .filter(kind -> stored.containsKey(kind.name()))
                .forEach(kind -> channels.put(kind, Channel.valueOf(stored.get(kind.name()).s())));
        return channels;
    }
}
