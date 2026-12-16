package com.platform.notification.config.telegram;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.regions.providers.AwsRegionProvider;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;

@Configuration
public class SecretsManagerClientConfig {

    @Bean
    public SecretsManagerClient secretsManagerClient(
            TelegramProperties properties,
            AwsRegionProvider regionProvider,
            AwsCredentialsProvider credentialsProvider) {
        var builder = SecretsManagerClient.builder()
                .region(regionProvider.getRegion())
                .credentialsProvider(credentialsProvider);
        properties.secretsEndpointOverride().ifPresent(builder::endpointOverride);
        return builder.build();
    }
}
