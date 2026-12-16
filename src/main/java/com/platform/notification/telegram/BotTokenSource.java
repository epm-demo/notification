package com.platform.notification.telegram;

import com.platform.notification.config.telegram.TelegramProperties;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;
import software.amazon.awssdk.services.secretsmanager.model.ResourceNotFoundException;

@Component
@RequiredArgsConstructor
public class BotTokenSource {

    private final SecretsManagerClient secretsManager;
    private final TelegramProperties properties;

    public Optional<BotToken> read() {
        try {
            var secret = secretsManager.getSecretValue(request -> request.secretId(properties.secretId()));
            return Optional.ofNullable(secret.secretString())
                    .map(String::strip)
                    .filter(value -> !value.isEmpty())
                    .map(BotToken::new);
        } catch (ResourceNotFoundException e) {
            return Optional.empty();
        } catch (SdkException e) {
            throw new TokenUnreadableException(properties.secretId(), e);
        }
    }
}
