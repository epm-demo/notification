package com.platform.notification.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.platform.notification.config.telegram.TelegramProperties;
import java.net.URI;
import java.time.Duration;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;
import software.amazon.awssdk.services.secretsmanager.model.GetSecretValueRequest;
import software.amazon.awssdk.services.secretsmanager.model.GetSecretValueResponse;
import software.amazon.awssdk.services.secretsmanager.model.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
class BotTokenSourceTest {

    private static final String TOKEN = "123456789:AAH-fake_TokenValue";

    @Mock
    private SecretsManagerClient secretsManager;

    private BotTokenSource tokenSource;

    @BeforeEach
    void setUp() {
        var properties = new TelegramProperties("epm-demo/telegram-bot-token", "",
                URI.create("https://api.telegram.org"),
                Duration.ofMinutes(5), Duration.ofSeconds(20), Duration.ofSeconds(10),
                new TelegramProperties.CircuitBreakerSettings(50, 10, 5, Duration.ofSeconds(30), 2));
        tokenSource = new BotTokenSource(secretsManager, properties);
    }

    @Test
    void read_shouldReturnTrimmedToken_whenSecretHasWhitespace() {
        givenSecret("  " + TOKEN + "\n");

        assertThat(tokenSource.read()).contains(new BotToken(TOKEN));
    }

    @Test
    void read_shouldBeEmpty_whenSecretEmpty() {
        givenSecret("");

        assertThat(tokenSource.read()).isEmpty();
    }

    @Test
    void read_shouldBeEmpty_whenSecretWhitespace() {
        givenSecret(" \t\n ");

        assertThat(tokenSource.read()).isEmpty();
    }

    @Test
    void read_shouldBeEmpty_whenSecretHasNoString() {
        givenSecret(null);

        assertThat(tokenSource.read()).isEmpty();
    }

    @Test
    void read_shouldBeEmpty_whenSecretMissing() {
        when(secretsManager.getSecretValue(any(Consumer.class)))
                .thenThrow(ResourceNotFoundException.builder().message("not found").build());

        assertThat(tokenSource.read()).isEmpty();
    }

    @Test
    void read_shouldThrowUnreadable_whenSecretsManagerFails() {
        var failure = SdkClientException.create("connection refused");
        when(secretsManager.getSecretValue(any(Consumer.class))).thenThrow(failure);

        assertThatThrownBy(() -> tokenSource.read())
                .isInstanceOf(TokenUnreadableException.class)
                .hasCause(failure)
                .hasMessageContaining("epm-demo/telegram-bot-token");
    }

    @SuppressWarnings("unchecked")
    private void givenSecret(String value) {
        when(secretsManager.getSecretValue(any(Consumer.class)))
                .thenAnswer(invocation -> {
                    var builder = GetSecretValueRequest.builder();
                    invocation.<Consumer<GetSecretValueRequest.Builder>>getArgument(0).accept(builder);
                    assertThat(builder.build().secretId()).isEqualTo("epm-demo/telegram-bot-token");
                    return GetSecretValueResponse.builder().secretString(value).build();
                });
    }
}
