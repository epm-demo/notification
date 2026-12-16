package com.platform.notification.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;

import com.platform.notification.config.telegram.TelegramProperties;
import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.telegram.LinkStatus;
import com.platform.notification.entities.telegram.TelegramLink;
import com.platform.notification.repositories.PreferencesRepository;
import com.platform.notification.repositories.TelegramLinkRepository;
import com.platform.notification.service.notification.NotificationKind;
import com.platform.notification.support.EventMessages;
import com.platform.notification.support.FakeTelegram.Reply;
import com.platform.notification.support.IntegrationTest;
import com.platform.notification.support.TelemetryCapture;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.ServerSocket;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.json.JsonMapper;

@AutoConfigureTracing
@Import(TelemetryCapture.class)
@ExtendWith(OutputCaptureExtension.class)
class TelegramTokenLeakIT extends IntegrationTest {

    private static final Duration FAILURE_TIMEOUT = Duration.ofSeconds(30);
    private static final Pattern UNREDACTED_BOT_PATH = Pattern.compile("/bot(?!<redacted>)");

    private final List<String> canaries = new ArrayList<>();
    private final List<Throwable> failures = new ArrayList<>();

    @Autowired
    private TelemetryCapture telemetry;

    @Autowired
    private TelegramProperties properties;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private TelegramBot telegramBot;

    @Autowired
    private TelegramLinkRepository telegramLinks;

    @Autowired
    private PreferencesRepository preferences;

    @Test
    void token_shouldNeverAppearInLogsSpansObservationsOrExceptions_whenEveryTelegramCallFails(CapturedOutput output)
            throws IOException {
        activateWithRejectedToken();
        activateWithFailingGetMe();
        pollThroughEveryFailure();
        deliverThroughEveryFailure();
        callDeadAndSlowEndpoints();

        assertThat(telemetry.spans()).isNotEmpty();
        assertThat(telemetry.observations()).isNotEmpty();
        for (var canary : canaries) {
            assertThat(output.getAll()).doesNotContain(canary);
            assertThat(telemetry.all()).noneMatch(entry -> entry.contains(canary));
            assertThat(failures).noneMatch(failure -> describe(failure).contains(canary));
        }
        assertThat(telemetry.all()).noneMatch(entry -> UNREDACTED_BOT_PATH.matcher(entry).find());
        assertThat(failures).isNotEmpty().noneMatch(failure -> UNREDACTED_BOT_PATH.matcher(describe(failure)).find());
    }

    private void activateWithRejectedToken() {
        telegram.script("getMe", Reply.error(401, "Unauthorized"));
        turnTelegramOn(newCanary());
        assertThat(telegramBot.isActive()).isFalse();
    }

    private void activateWithFailingGetMe() {
        telegram.script("getMe", Reply.of(502, "<html>Bad Gateway</html>"));
        turnTelegramOn(newCanary());
        assertThat(telegramBot.isActive()).isFalse();
    }

    private void pollThroughEveryFailure() {
        telegram.script("getUpdates",
                Reply.error(409, "Conflict: terminated by other getUpdates request"),
                Reply.error(500, "Internal Server Error"),
                Reply.rateLimited(1),
                Reply.error(404, "Not Found"));
        turnTelegramOn(newCanary());
        await().atMost(FAILURE_TIMEOUT).until(() -> !telegramBot.isActive());
    }

    private void deliverThroughEveryFailure() {
        turnTelegramOn(newCanary());
        telegram.script("sendMessage",
                Reply.rateLimited(1),
                Reply.error(500, "Internal Server Error"),
                Reply.delayed(Duration.ofSeconds(3)),
                Reply.error(403, "Forbidden: bot was blocked by the user"));
        var address = deliverReportByTelegram();
        await().atMost(FAILURE_TIMEOUT).until(() -> !emails.sentTo(address).isEmpty());
        var slowAddress = deliverReportByTelegram();
        await().atMost(FAILURE_TIMEOUT).until(() -> !emails.sentTo(slowAddress).isEmpty());
        var blockedAddress = deliverReportByTelegram();
        await().atMost(FAILURE_TIMEOUT).until(() -> !emails.sentTo(blockedAddress).isEmpty());
    }

    private void callDeadAndSlowEndpoints() throws IOException {
        var token = new BotToken(newCanary());
        var refused = botApiAt(URI.create("http://127.0.0.1:" + closedPort()));
        failures.add(catchThrowable(() -> refused.getMe(token)));
        failures.add(catchThrowable(() -> refused.sendMessage(token, 1, "hello")));
        telegram.script("getMe", Reply.delayed(Duration.ofSeconds(3)));
        failures.add(catchThrowable(() -> botApiAt(telegram.baseUrl()).getMe(token)));
        telegram.script("getUpdates", Reply.of(200, "not json"));
        failures.add(catchThrowable(() -> botApiAt(telegram.baseUrl()).getUpdates(token, 0)));
        failures.add(new TelegramApiException("getMe", 401, "Unauthorized /bot" + token.value(), 0));
        assertThat(failures).doesNotContainNull();
    }

    private String deliverReportByTelegram() {
        var clientId = UUID.randomUUID();
        var address = EventMessages.uniqueAddress(clientId.toString());
        putEmailRecipient(clientId.toString(), address);
        telegramLinks.save(new TelegramLink(clientId, ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE),
                "Jane Doe", LinkStatus.LINKED, Instant.now()));
        var choices = new EnumMap<NotificationKind, Channel>(NotificationKind.class);
        for (var kind : NotificationKind.values()) {
            choices.put(kind, Channel.TELEGRAM);
        }
        preferences.save(clientId, choices, Instant.now());
        bus.publish("ReportReady", EventMessages.envelope("ReportReady",
                EventMessages.reportReadyPayload(clientId.toString())));
        return address;
    }

    private TelegramBotApi botApiAt(URI baseUrl) {
        var shortTimeouts = new TelegramProperties(properties.secretId(), properties.secretsEndpoint(), baseUrl,
                properties.tokenRefresh(), Duration.ofSeconds(1), Duration.ofSeconds(1));
        return new TelegramBotApi(new TelegramHttpTransport(shortTimeouts, jsonMapper), shortTimeouts);
    }

    private String newCanary() {
        var canary = ThreadLocalRandom.current().nextInt(100_000_000, 999_999_999) + ":CANARY-" + UUID.randomUUID();
        canaries.add(canary);
        return canary;
    }

    private static int closedPort() throws IOException {
        try (var socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static String describe(Throwable failure) {
        var trace = new StringWriter();
        failure.printStackTrace(new PrintWriter(trace));
        return failure + " " + failure.getMessage() + " " + trace;
    }
}
