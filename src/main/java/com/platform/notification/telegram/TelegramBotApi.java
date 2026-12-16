package com.platform.notification.telegram;

import com.platform.notification.config.telegram.TelegramProperties;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

@Component
public class TelegramBotApi {

    private static final String GET_ME = "getMe";
    private static final String GET_UPDATES = "getUpdates";
    private static final String SEND_MESSAGE = "sendMessage";
    private static final String PRIVATE_CHAT = "private";
    private static final int OK_WITHOUT_USERNAME = 200;

    private final TelegramHttpTransport transport;
    private final Duration requestTimeout;
    private final Duration pollTimeout;

    public TelegramBotApi(TelegramHttpTransport transport, TelegramProperties properties) {
        this.transport = transport;
        this.requestTimeout = properties.requestTimeout();
        this.pollTimeout = properties.pollTimeout();
    }

    public String getMe(BotToken token) {
        var username = call(token, GET_ME, Map.of(), requestTimeout).path("username").asString("");
        if (username.isBlank()) {
            throw new TelegramApiException(GET_ME, OK_WITHOUT_USERNAME, "the bot has no username", 0);
        }
        return username;
    }

    public UpdateBatch getUpdates(BotToken token, long offset) {
        var parameters = Map.<String, Object>of(
                "offset", offset,
                "timeout", pollTimeout.toSeconds(),
                "allowed_updates", List.of("message"));
        var result = call(token, GET_UPDATES, parameters, pollTimeout.plus(requestTimeout));
        var updates = StreamSupport.stream(result.spliterator(), false).toList();
        var nextOffset = updates.stream()
                .mapToLong(update -> update.path("update_id").asLong(offset - 1) + 1)
                .max()
                .orElse(offset);
        return new UpdateBatch(nextOffset, privateTextMessages(updates));
    }

    public void sendMessage(BotToken token, long chatId, String text) {
        var parameters = Map.<String, Object>of(
                "chat_id", chatId,
                "text", text,
                "link_preview_options", Map.of("is_disabled", true));
        call(token, SEND_MESSAGE, parameters, requestTimeout);
    }

    private JsonNode call(BotToken token, String method, Map<String, Object> parameters, Duration timeout) {
        var response = transport.post(token, method, parameters, timeout);
        var body = response.body();
        if (body.path("ok").asBoolean(false)) {
            return body.path("result");
        }
        throw new TelegramApiException(
                method,
                body.path("error_code").asInt(response.statusCode()),
                body.path("description").asString("no description"),
                body.path("parameters").path("retry_after").asLong(0));
    }

    private static List<IncomingMessage> privateTextMessages(List<JsonNode> updates) {
        return updates.stream()
                .map(update -> update.path("message"))
                .filter(message -> PRIVATE_CHAT.equals(message.path("chat").path("type").asString(""))
                        && message.path("text").isString())
                .map(TelegramBotApi::toIncomingMessage)
                .toList();
    }

    private static IncomingMessage toIncomingMessage(JsonNode message) {
        var chat = message.path("chat");
        return new IncomingMessage(chat.path("id").asLong(0), chatName(chat), message.path("text").asString(""));
    }

    private static String chatName(JsonNode chat) {
        var fullName = (chat.path("first_name").asString("") + " " + chat.path("last_name").asString("")).strip();
        return fullName.isEmpty() ? chat.path("username").asString("Telegram") : fullName;
    }
}
