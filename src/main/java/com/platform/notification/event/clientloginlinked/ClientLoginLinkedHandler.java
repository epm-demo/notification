package com.platform.notification.event.clientloginlinked;

import com.platform.notification.event.EventHandler;
import com.platform.notification.event.EventPayloadReader;
import com.platform.notification.logging.LogEvent;
import com.platform.notification.repositories.LoginLinkRepository;
import com.platform.notification.service.payload.ClientLoginLinkedPayload;
import com.platform.notification.service.payload.EventEnvelope;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

@Slf4j
@Component
@RequiredArgsConstructor
public class ClientLoginLinkedHandler implements EventHandler {

    private static final String EVENT_TYPE = "ClientLoginLinked";

    private final EventPayloadReader payloadReader;
    private final LoginLinkRepository loginLinkRepository;

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }

    @Override
    public void handle(EventEnvelope<JsonNode> envelope) {
        var link = payloadReader.read(envelope.payload(), ClientLoginLinkedPayload.class);
        loginLinkRepository.save(link.subjectId(), link.clientId());
        log.atInfo()
                .addKeyValue("event", LogEvent.LOGIN_LINK_SAVED)
                .addKeyValue("eventId", envelope.eventId())
                .addKeyValue("clientId", link.clientId())
                .log("Login link saved");
    }
}
