package com.platform.notification.event.clientchanged;

import com.platform.notification.event.EventHandler;
import com.platform.notification.event.EventPayloadReader;
import com.platform.notification.logging.LogEvent;
import com.platform.notification.service.payload.ClientChangedPayload;
import com.platform.notification.service.payload.EventEnvelope;
import com.platform.notification.service.recipient.RecipientService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

@Slf4j
@Component
@RequiredArgsConstructor
public class ClientChangedHandler implements EventHandler {

    private static final String EVENT_TYPE = "ClientChanged";

    private final EventPayloadReader payloadReader;
    private final RecipientService recipientService;

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }

    @Override
    public void handle(EventEnvelope<JsonNode> envelope) {
        var client = payloadReader.read(envelope.payload(), ClientChangedPayload.class);
        recipientService.save(client);
        log.atInfo()
                .addKeyValue("event", LogEvent.RECIPIENT_SAVED)
                .addKeyValue("eventId", envelope.eventId())
                .addKeyValue("clientId", client.clientId())
                .log("Recipient saved");
    }
}
