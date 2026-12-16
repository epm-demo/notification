package com.platform.notification.config.security;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Profile;
import org.springframework.validation.annotation.Validated;

@Profile("!local")
@Validated
@ConfigurationProperties("notification.security")
public record SecurityProperties(@NotBlank String issuerUri, @NotBlank String jwkSetUri, @NotBlank String clientId) {}
