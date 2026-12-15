package com.platform.notification.event.reportready;

import com.platform.notification.event.EventHandler;
import com.platform.notification.event.EventPayloadReader;
import com.platform.notification.service.notification.NotificationDispatcher;
import com.platform.notification.service.notification.ReportReadyNotification;
import com.platform.notification.service.payload.EventEnvelope;
import com.platform.notification.service.payload.EventReference;
import com.platform.notification.service.payload.ReportReadyPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

@Component
@RequiredArgsConstructor
public class ReportReadyHandler implements EventHandler {

    private static final String EVENT_TYPE = "ReportReady";

    private final EventPayloadReader payloadReader;
    private final NotificationDispatcher dispatcher;

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }

    @Override
    public void handle(EventEnvelope<JsonNode> envelope) {
        var report = payloadReader.read(envelope.payload(), ReportReadyPayload.class);
        dispatcher.dispatch(
                new ReportReadyNotification(report.clientId(), report.downloadUrl(), report.expiresAt()),
                EventReference.of(envelope));
    }
}
