package com.platform.notification.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.platform.notification.config.telegram.TelegramProperties;
import java.net.URI;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class TelegramBotApiTest {

    private static final BotToken TOKEN = new BotToken("123456789:AAH-fake_Token");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Mock
    private TelegramHttpTransport transport;

    private TelegramBotApi botApi;

    @BeforeEach
    void setUp() {
        var properties = new TelegramProperties("epm-demo/telegram-bot-token", "",
                URI.create("https://api.telegram.org"),
                Duration.ofMinutes(5), Duration.ofSeconds(20), Duration.ofSeconds(10),
                new TelegramProperties.CircuitBreakerSettings(50, 10, 5, Duration.ofSeconds(30), 2));
        botApi = new TelegramBotApi(transport, properties);
    }

    @Test
    void getMe_shouldReturnUsername_whenBotHasOne() {
        givenReply("getMe", 200, "{\"ok\":true,\"result\":{\"username\":\"epm_bot\"}}");

        assertThat(botApi.getMe(TOKEN)).isEqualTo("epm_bot");
    }

    @Test
    void getMe_shouldFail_whenBotHasNoUsername() {
        givenReply("getMe", 200, "{\"ok\":true,\"result\":{\"id\":1}}");

        assertThatThrownBy(() -> botApi.getMe(TOKEN)).isInstanceOf(TelegramApiException.class);
    }

    @Test
    void call_shouldUseHttpStatusAndDefaults_whenErrorBodyIsBare() {
        givenReply("getMe", 502, "{}");

        assertThatThrownBy(() -> botApi.getMe(TOKEN))
                .isInstanceOfSatisfying(TelegramApiException.class, e -> {
                    assertThat(e.errorCode()).isEqualTo(502);
                    assertThat(e.retryAfter()).isEmpty();
                })
                .hasMessageContaining("no description");
    }

    @Test
    void call_shouldReadRetryAfter_whenRateLimited() {
        givenReply("sendMessage", 429,
                "{\"ok\":false,\"error_code\":429,\"description\":\"Too Many Requests\",\"parameters\":{\"retry_after\":3}}");

        assertThatThrownBy(() -> botApi.sendMessage(TOKEN, 1, "hi"))
                .isInstanceOfSatisfying(TelegramApiException.class,
                        e -> assertThat(e.retryAfter()).contains(Duration.of(3, ChronoUnit.SECONDS)));
    }

    @Test
    void getUpdates_shouldKeepOffset_whenNoUpdates() {
        givenReply("getUpdates", 200, "{\"ok\":true,\"result\":[]}");

        assertThat(botApi.getUpdates(TOKEN, 41)).isEqualTo(new UpdateBatch(41, List.of()));
    }

    @Test
    void getUpdates_shouldKeepOnlyPrivateTextAndNameChats_whenMixedUpdates() {
        givenReply("getUpdates", 200,
                """
                        {"ok":true,"result":[
                          {"update_id":10,"message":{"chat":{"id":1,"type":"private","first_name":"Jane","last_name":"Doe"},"text":"a"}},
                          {"update_id":11,"message":{"chat":{"id":2,"type":"private","username":"jdoe"},"text":"b"}},
                          {"update_id":12,"message":{"chat":{"id":3,"type":"private"},"text":"c"}},
                          {"update_id":13,"message":{"chat":{"id":4,"type":"group","title":"G"},"text":"d"}},
                          {"update_id":14,"message":{"chat":{"id":5,"type":"private","first_name":"Pic"},"photo":[]}},
                          {"update_id":15,"edited_message":{"chat":{"id":6,"type":"private"},"text":"e"}}
                        ]}""");

        var batch = botApi.getUpdates(TOKEN, 10);

        assertThat(batch.nextOffset()).isEqualTo(16);
        assertThat(batch.messages()).containsExactly(
                new IncomingMessage(1, "Jane Doe", "a"),
                new IncomingMessage(2, "jdoe", "b"),
                new IncomingMessage(3, "Telegram", "c"));
    }

    private void givenReply(String method, int status, String body) {
        when(transport.post(eq(TOKEN), eq(method), anyMap(), any()))
                .thenReturn(new TelegramResponse(status, JSON.readTree(body)));
    }
}
