package com.platform.notification.support;

import java.net.URI;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;
import software.amazon.awssdk.services.secretsmanager.model.ResourceExistsException;
import software.amazon.awssdk.services.secretsmanager.model.FilterNameStringType;

public final class BotSecret {

    public static final String SECRET_ID = "epm-demo/telegram-bot-token";

    private static final BotSecret INSTANCE = new BotSecret();

    private final SecretsManagerClient client;

    private BotSecret() {
        client = SecretsManagerClient.builder()
                .endpointOverride(URI.create(TestContainers.motoEndpoint()))
                .region(Region.of(TestContainers.AWS_REGION))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(TestContainers.AWS_ACCESS_KEY, TestContainers.AWS_SECRET_KEY)))
                .build();
    }

    public static BotSecret instance() {
        return INSTANCE;
    }

    public void put(String value) {
        try {
            client.createSecret(request -> request.name(SECRET_ID).secretString(value));
        } catch (ResourceExistsException e) {
            client.putSecretValue(request -> request.secretId(SECRET_ID).secretString(value));
        }
    }

    public void delete() {
        if (exists()) {
            client.deleteSecret(request -> request.secretId(SECRET_ID).forceDeleteWithoutRecovery(true));
        }
    }

    private boolean exists() {
        return client.listSecrets(request -> request.filters(filter -> filter.key(FilterNameStringType.NAME)
                .values(SECRET_ID)))
                .secretList()
                .stream()
                .anyMatch(secret -> SECRET_ID.equals(secret.name()));
    }
}
