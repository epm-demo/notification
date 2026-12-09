package com.platform.notification.event;

import com.platform.notification.logging.LogEvent;
import com.platform.notification.service.notification.NotificationDispatcher;
import com.platform.notification.service.notification.OrderRejectedNotification;
import com.platform.notification.service.payload.EventEnvelope;
import com.platform.notification.service.payload.OrderRejectedPayload;
import java.util.UUID;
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
        if (order.orderId().isEmpty()) {
            logSkipped(order);
            return;
        }
        dispatcher.dispatch(toNotification(order));
    }

    private static void logSkipped(OrderRejectedPayload order) {
        log.atInfo()
                .addKeyValue("event", LogEvent.ORDER_REJECTION_SKIPPED)
                .addKeyValue("sourceOrderId", order.sourceOrderId())
                .addKeyValue("clientId", order.clientId())
                .log("Rejected order was never stored, no notification sent");
    }

    private static OrderRejectedNotification toNotification(OrderRejectedPayload order) {
        var orderReference = order.orderId().map(UUID::toString).orElseThrow();
        return order.reason()
                .map(reason -> new OrderRejectedNotification(order.clientId(), orderReference, reason))
                .orElseGet(() -> new OrderRejectedNotification(order.clientId(), orderReference));
    }
}
