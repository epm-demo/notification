package com.platform.notification.support;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

public final class SentEmails {

    private static final String DATA_PATH = "/moto-api/data.json";

    private static final SentEmails INSTANCE = new SentEmails();

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public record SentEmail(String id, String source, List<String> toAddresses, String subject, String body) {}

    private SentEmails() {}

    public static SentEmails instance() {
        return INSTANCE;
    }

    public List<SentEmail> all() {
        var emails = new ArrayList<SentEmail>();
        fetchData().path("ses").path("Message").forEach(message -> emails.add(toSentEmail(message)));
        return emails;
    }

    public List<SentEmail> sentTo(String address) {
        return all().stream()
                .filter(email -> email.toAddresses().contains(address))
                .toList();
    }

    private JsonNode fetchData() {
        var request = HttpRequest.newBuilder(URI.create(TestContainers.motoEndpoint() + DATA_PATH)).GET().build();
        try {
            var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            return jsonMapper.readTree(response.body());
        } catch (IOException e) {
            throw new IllegalStateException("Moto data is not readable", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while reading Moto data", e);
        }
    }

    private static SentEmail toSentEmail(JsonNode message) {
        var recipients = new ArrayList<String>();
        message.path("destinations").path("ToAddresses").forEach(address -> recipients.add(address.asString()));
        return new SentEmail(
                message.path("id").asString(),
                message.path("source").asString(),
                List.copyOf(recipients),
                message.path("subject").asString(),
                message.path("body").asString());
    }
}
