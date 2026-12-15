package com.platform.notification.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.platform.notification.support.EventMessages;
import com.platform.notification.support.IntegrationTest;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class EventDeduplicationIT extends IntegrationTest {

    private static final Duration DEFAULT_INBOX_TTL = Duration.ofDays(14);
    private static final String INVALID_ADDRESS = "not-an-email-address";

    static Stream<Arguments> notifyingEvents() {
        return Stream.of(
                event("OrderAccepted", clientId -> EventMessages.orderAcceptedPayload(
                        UUID.randomUUID().toString(), clientId)),
                event("OrderRejected", clientId -> EventMessages.orderRejectedPayload(
                        "\"" + UUID.randomUUID() + "\"", clientId)),
                event("ReportReady", EventMessages::reportReadyPayload));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("notifyingEvents")
    void consume_shouldSendOneEmailAndLogDuplicate_whenSameEventDeliveredTwice(
            String eventType, Function<String, String> payload, CapturedOutput output) {
        var clientId = UUID.randomUUID().toString();
        var address = registerRecipient(clientId);
        var eventId = UUID.randomUUID();
        var message = EventMessages.envelope(eventId, eventType, payload.apply(clientId));

        bus.publish(eventType, message);
        bus.publish(eventType, message);

        var duplicateLine = awaitLogLine(output, "EVENT_DUPLICATE_SKIPPED", eventId);
        awaitEmailTo(address);
        awaitNotificationQueueDrained();
        assertThat(duplicateLine).contains(eventType);
        assertThat(emails.sentTo(address)).hasSize(1);
    }

    @Test
    void consume_shouldSendAgain_whenSameOrderArrivesWithNewEventId() {
        var clientId = UUID.randomUUID().toString();
        var address = registerRecipient(clientId);
        var payload = EventMessages.orderAcceptedPayload(UUID.randomUUID().toString(), clientId);

        var firstEventId = UUID.randomUUID();
        var secondEventId = UUID.randomUUID();

        bus.publish("OrderAccepted", EventMessages.envelope(firstEventId, "OrderAccepted", payload));
        bus.publish("OrderAccepted", EventMessages.envelope(secondEventId, "OrderAccepted", payload));

        await().atMost(DELIVERY_TIMEOUT)
                .pollInterval(POLL_INTERVAL)
                .until(() -> emails.sentTo(address), sent -> sent.size() == 2);
        assertThat(Stream.of(firstEventId, secondEventId).map(aws::findInboxItem)).allMatch(Optional::isPresent);
    }

    @Test
    void consume_shouldRecordEventInNotificationTableWithTtl_whenEmailSent() {
        var clientId = UUID.randomUUID().toString();
        var address = registerRecipient(clientId);
        var eventId = UUID.randomUUID();
        var publishedAt = Instant.now();

        bus.publish("ReportReady", EventMessages.envelope(eventId, "ReportReady",
                EventMessages.reportReadyPayload(clientId)));
        awaitEmailTo(address);

        var item = aws.findInboxItem(eventId).orElseThrow();
        var receivedAt = Instant.parse(item.get("receivedAt").s());
        assertThat(item.get("eventType").s()).isEqualTo("ReportReady");
        assertThat(receivedAt).isBetween(publishedAt, Instant.now());
        assertThat(Long.parseLong(item.get("expiresAt").n()))
                .isEqualTo(receivedAt.plus(DEFAULT_INBOX_TTL).getEpochSecond());
    }

    @Test
    void consume_shouldWriteNoInboxRecord_whenRejectionSkippedForUnknownClient() {
        var eventId = UUID.randomUUID();

        bus.publish("OrderRejected", EventMessages.envelope(eventId, "OrderRejected",
                EventMessages.orderRejectedPayload("null", UUID.randomUUID().toString())));
        awaitNotificationQueueDrained();

        assertThat(aws.findInboxItem(eventId)).isEmpty();
    }

    @Test
    void consume_shouldSendOnceOnRedelivery_whenFirstSesSendFails(CapturedOutput output) {
        var clientId = UUID.randomUUID().toString();
        putEmailRecipient(clientId, INVALID_ADDRESS);
        var eventId = UUID.randomUUID();
        bus.publish("OrderAccepted", EventMessages.envelope(eventId, "OrderAccepted",
                EventMessages.orderAcceptedPayload(UUID.randomUUID().toString(), clientId)));
        awaitLogLine(output, "EMAIL_SEND_ATTEMPT", eventId);
        var address = EventMessages.uniqueAddress(clientId);

        putEmailRecipient(clientId, address);

        awaitEmailTo(address);
        awaitNotificationQueueDrained();
        assertThat(emails.sentTo(address)).hasSize(1);
        assertThat(emails.sentTo(INVALID_ADDRESS)).isEmpty();
        assertThat(logLines(output, "EVENT_DUPLICATE_SKIPPED", eventId)).isEmpty();
    }

    private static Arguments event(String eventType, Function<String, String> payload) {
        return Arguments.of(eventType, Named.of("payload", payload));
    }

    private String registerRecipient(String clientId) {
        var address = EventMessages.uniqueAddress(clientId);
        putEmailRecipient(clientId, address);
        return address;
    }

    private String awaitLogLine(CapturedOutput output, String logEvent, UUID eventId) {
        return await().atMost(DELIVERY_TIMEOUT)
                .pollInterval(POLL_INTERVAL)
                .until(() -> logLines(output, logEvent, eventId), lines -> !lines.isEmpty())
                .getFirst();
    }

    private static List<String> logLines(CapturedOutput output, String logEvent, UUID eventId) {
        return output.getAll()
                .lines()
                .filter(line -> line.contains(logEvent))
                .filter(line -> line.contains(eventId.toString()))
                .toList();
    }
}
