package com.platform.notification.event;

import com.platform.notification.service.payload.EventEnvelope;
import tools.jackson.databind.JsonNode;

public interface EventHandler {

    String eventType();

    void handle(EventEnvelope<JsonNode> envelope);
}
