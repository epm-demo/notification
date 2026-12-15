package com.platform.notification.event.orderrejected;

import com.platform.notification.event.EventHandler;
import com.platform.notification.event.EventPayloadReader;
import com.platform.notification.logging.LogEvent;
import com.platform.notification.service.notification.NotificationDispatcher;
import com.platform.notification.service.notification.OrderRejectedNotification;
import com.platform.notification.service.notification.ShortOrderId;
import com.platform.notification.service.payload.EventEnvelope;
import com.platform.notification.service.payload.EventReference;
import com.platform.notification.service.payload.OrderRejectedPayload;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderRejectedHandler implements EventHandler {

    private static final String EVENT_TYPE = "OrderRejected";

    private final EventPayloadReader payloadReader;
    private final NotificationDispatcher dispatcher;

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }

    @Override
    public void handle(EventEnvelope<JsonNode> envelope) {
        var order = payloadReader.read(envelope.payload(), OrderRejectedPayload.class);
        var notification = toNotification(order);
        var event = EventReference.of(envelope);
        if (order.orderId().isPresent()) {
            dispatcher.dispatch(notification, event);
        } else if (!dispatcher.dispatchIfRecipientKnown(notification, event)) {
            logSkipped(order);
        }
    }

    private static void logSkipped(OrderRejectedPayload order) {
        log.atInfo()
                .addKeyValue("event", LogEvent.ORDER_REJECTION_SKIPPED)
                .addKeyValue("sourceOrderId", order.sourceOrderId())
                .addKeyValue("clientId", order.clientId())
                .log("Rejected order was never stored and the client is unknown, no notification sent");
    }

    private static OrderRejectedNotification toNotification(OrderRejectedPayload order) {
        var orderReference = ShortOrderId.of(order.sourceOrderId());
        return order.reason()
                .map(reason -> new OrderRejectedNotification(order.clientId(), orderReference, reason))
                .orElseGet(() -> new OrderRejectedNotification(order.clientId(), orderReference));
    }
}
