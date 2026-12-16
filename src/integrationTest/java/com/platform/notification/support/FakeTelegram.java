package com.platform.notification.support;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.ConcurrentNavigableMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

public final class FakeTelegram {

    public static final String BOT_USERNAME = "epm_test_bot";

    private static final Duration UPDATE_WAIT = Duration.ofMillis(300);
    private static final String OK_EMPTY = "{\"ok\":true,\"result\":true}";
    private static final Duration UPDATE_POLL_STEP = Duration.ofMillis(20);
    private static final Pattern OFFSET = Pattern.compile("\"offset\":(\\d+)");
    private static final AtomicLong UPDATE_IDS = new AtomicLong(1_000);
    private static final FakeTelegram INSTANCE = new FakeTelegram();

    public record Call(String method, String path, String body, Instant at) {}

    public record Reply(int status, String body, Duration delay) {

        public static Reply of(int status, String body) {
            return new Reply(status, body, Duration.ZERO);
        }

        public static Reply error(int errorCode, String description) {
            return of(errorCode, "{\"ok\":false,\"error_code\":%d,\"description\":\"%s\"}"
                    .formatted(errorCode, description));
        }

        public static Reply rateLimited(int retryAfterSeconds) {
            return of(429, "{\"ok\":false,\"error_code\":429,\"description\":\"Too Many Requests: retry after %d\","
                    .formatted(retryAfterSeconds)
                    + "\"parameters\":{\"retry_after\":%d}}".formatted(retryAfterSeconds));
        }

        public static Reply delayed(Duration delay) {
            return new Reply(200, OK_EMPTY, delay);
        }
    }

    private final HttpServer server;
    private final Map<String, Deque<Reply>> scriptedReplies = new ConcurrentHashMap<>();
    private final ConcurrentNavigableMap<Long, String> pendingUpdates = new ConcurrentSkipListMap<>();
    private final List<Call> calls = new CopyOnWriteArrayList<>();

    private FakeTelegram() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/", this::handle);
        server.start();
    }

    public static FakeTelegram instance() {
        return INSTANCE;
    }

    public URI baseUrl() {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort());
    }

    public void script(String method, Reply... replies) {
        scriptedReplies.computeIfAbsent(method, key -> new ConcurrentLinkedDeque<>()).addAll(List.of(replies));
    }

    public long pushPrivateMessage(long chatId, String text) {
        return pushMessage(chatId, "private", text);
    }

    public long pushMessage(long chatId, String chatType, String text) {
        var updateId = UPDATE_IDS.incrementAndGet();
        pendingUpdates.put(updateId, """
                {"update_id":%d,"message":{"message_id":1,"chat":{"id":%d,"type":"%s","first_name":"Jane",\
                "last_name":"Doe"},"text":"%s"}}""".formatted(updateId, chatId, chatType, text));
        return updateId;
    }

    public List<Call> calls(String method) {
        return calls.stream().filter(call -> call.method().equals(method)).toList();
    }

    public List<Call> allCalls() {
        return List.copyOf(calls);
    }

    public void reset() {
        scriptedReplies.clear();
        pendingUpdates.clear();
        calls.clear();
    }

    private void handle(HttpExchange exchange) throws IOException {
        var path = exchange.getRequestURI().getPath();
        var method = path.substring(path.lastIndexOf('/') + 1);
        var body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        calls.add(new Call(method, path, body, Instant.now()));
        var reply = nextReply(method, body);
        pause(reply.delay());
        var bytes = reply.body().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(reply.status(), bytes.length);
        try (var response = exchange.getResponseBody()) {
            response.write(bytes);
        }
    }

    private Reply nextReply(String method, String body) {
        var scripted = scriptedReplies.getOrDefault(method, new ConcurrentLinkedDeque<>()).pollFirst();
        if (scripted != null) {
            return scripted;
        }
        return switch (method) {
            case "getMe" -> Reply.of(200, "{\"ok\":true,\"result\":{\"id\":1,\"is_bot\":true,\"username\":\"%s\"}}"
                    .formatted(BOT_USERNAME));
            case "getUpdates" -> Reply.of(200,
                    "{\"ok\":true,\"result\":[" + String.join(",", awaitUpdates(offsetOf(body))) + "]}");
            case "sendMessage" -> Reply.of(200, "{\"ok\":true,\"result\":{\"message_id\":7}}");
            default -> Reply.of(200, OK_EMPTY);
        };
    }

    private List<String> awaitUpdates(long offset) {
        pendingUpdates.headMap(offset).clear();
        var deadline = Instant.now().plus(UPDATE_WAIT);
        while (pendingUpdates.isEmpty() && Instant.now().isBefore(deadline)) {
            pause(UPDATE_POLL_STEP);
        }
        return new ArrayList<>(pendingUpdates.values());
    }

    private static long offsetOf(String body) {
        var matcher = OFFSET.matcher(body);
        return matcher.find() ? Long.parseLong(matcher.group(1)) : 0;
    }

    private static void pause(Duration delay) {
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
