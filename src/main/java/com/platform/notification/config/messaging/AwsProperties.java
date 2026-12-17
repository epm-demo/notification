package com.platform.notification.config.messaging;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("notification.aws")
public record AwsProperties(
        @NotBlank String queueName,
        @NotBlank String recipientsTable,
        @NotBlank String telegramCodesTable,
        @NotBlank String inboxTable) {}
