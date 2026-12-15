package com.platform.notification.event.orderaccepted;

import com.platform.notification.event.EventHandler;
import com.platform.notification.event.EventPayloadReader;
import com.platform.notification.service.notification.NotificationDispatcher;
import com.platform.notification.service.notification.OrderAcceptedNotification;
import com.platform.notification.service.notification.ShortOrderId;
import com.platform.notification.service.payload.EventEnvelope;
import com.platform.notification.service.payload.EventReference;
import com.platform.notification.service.payload.OrderAcceptedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

@Component
@RequiredArgsConstructor
public class OrderAcceptedHandler implements EventHandler {

    private static final String EVENT_TYPE = "OrderAccepted";

    private final EventPayloadReader payloadReader;
    private final NotificationDispatcher dispatcher;

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }

    @Override
    public void handle(EventEnvelope<JsonNode> envelope) {
        var order = payloadReader.read(envelope.payload(), OrderAcceptedPayload.class);
        dispatcher.dispatch(new OrderAcceptedNotification(
                order.clientId(),
                ShortOrderId.of(order.sourceOrderId()),
                order.lines().size(),
                order.totalAmount()),
                EventReference.of(envelope));
    }
}
