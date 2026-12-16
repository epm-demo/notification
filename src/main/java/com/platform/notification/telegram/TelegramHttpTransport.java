package com.platform.notification.telegram;

import com.platform.notification.config.telegram.TelegramProperties;
import com.platform.notification.telegram.TelegramTransportException.FailureKind;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.MissingNode;

@Component
class TelegramHttpTransport {

    private final HttpClient httpClient;
    private final URI apiBaseUrl;
    private final JsonMapper jsonMapper;

    TelegramHttpTransport(TelegramProperties properties, JsonMapper jsonMapper) {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.requestTimeout())
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        this.apiBaseUrl = properties.apiBaseUrl();
        this.jsonMapper = jsonMapper;
    }

    TelegramResponse post(BotToken token, String method, Map<String, Object> parameters, Duration timeout) {
        var request = HttpRequest.newBuilder(methodUri(token, method))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(parameters)))
                .build();
        try {
            var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            return new TelegramResponse(response.statusCode(), readBody(response.body()));
        } catch (HttpTimeoutException e) {
            throw new TelegramTransportException(method, FailureKind.TIMEOUT, e.getMessage());
        } catch (IOException e) {
            throw new TelegramTransportException(method, FailureKind.CONNECTION, e.getClass().getSimpleName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TelegramTransportException(method, FailureKind.INTERRUPTED, "");
        }
    }

    private URI methodUri(BotToken token, String method) {
        return apiBaseUrl.resolve("/bot" + token.value() + "/" + method);
    }

    private JsonNode readBody(String body) {
        try {
            return jsonMapper.readTree(body);
        } catch (JacksonException e) {
            return MissingNode.getInstance();
        }
    }
}
