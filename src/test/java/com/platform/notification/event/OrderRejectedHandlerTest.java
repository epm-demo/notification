package com.platform.notification.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.platform.notification.service.notification.Notification;
import com.platform.notification.service.notification.NotificationDispatcher;
import com.platform.notification.service.notification.NotificationKind;
import com.platform.notification.service.notification.NotificationMessage;
import com.platform.notification.service.payload.EventEnvelope;
import com.platform.notification.service.payload.OrderRejectedPayload;
import com.platform.notification.support.NotificationFixtures;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class OrderRejectedHandlerTest {

    private static final UUID CLIENT_ID = UUID.randomUUID();
    private static final String SOURCE_ORDER_ID = "SF-2026-000318";

    private final JsonNode payloadNode = JsonMapper.builder().build().readTree("{\"sourceOrderId\":\"SF\"}");

    @Mock
    private EventPayloadReader payloadReader;

    @Mock
    private NotificationDispatcher dispatcher;

    @InjectMocks
    private OrderRejectedHandler handler;

    @Test
    void handle_shouldDispatchNotification_whenPayloadIsValid() {
        var orderId = UUID.randomUUID();

        var notification = handleAndCapture(new OrderRejectedPayload(orderId, SOURCE_ORDER_ID, CLIENT_ID, "Late"));

        assertThat(notification.kind()).isEqualTo(NotificationKind.ORDER_REJECTED);
        assertThat(notification.clientId()).isEqualTo(CLIENT_ID);
        var message = compose(notification);
        assertThat(message.subject()).contains(orderId.toString());
        assertThat(message.body()).contains(orderId.toString()).contains("Reason: Late");
    }

    @Test
    void handle_shouldDispatchWithoutReason_whenReasonAbsent() {
        var orderId = UUID.randomUUID();

        var notification = handleAndCapture(new OrderRejectedPayload(orderId, SOURCE_ORDER_ID, CLIENT_ID, null));

        assertThat(compose(notification).body()).isEqualTo("Your order " + orderId + " has been rejected.");
    }

    @Test
    void handle_shouldNotDispatch_whenOrderIdAbsent() {
        when(payloadReader.read(payloadNode, OrderRejectedPayload.class))
                .thenReturn(new OrderRejectedPayload(null, SOURCE_ORDER_ID, CLIENT_ID, "Unknown client"));

        handler.handle(new EventEnvelope<>(UUID.randomUUID(), "OrderRejected", 1, Instant.now(), payloadNode));

        verifyNoInteractions(dispatcher);
    }

    @Test
    void handle_shouldLogSkipWithoutPersonalData_whenOrderIdAbsent(CapturedOutput output) {
        when(payloadReader.read(payloadNode, OrderRejectedPayload.class))
                .thenReturn(new OrderRejectedPayload(null, SOURCE_ORDER_ID, CLIENT_ID, "Unknown client"));

        handler.handle(new EventEnvelope<>(UUID.randomUUID(), "OrderRejected", 1, Instant.now(), payloadNode));

        assertThat(output.getAll())
                .contains("ORDER_REJECTION_SKIPPED")
                .contains(SOURCE_ORDER_ID)
                .contains(CLIENT_ID.toString())
                .doesNotContain("Unknown client");
    }

    @Test
    void eventType_shouldBeOrderRejected() {
        assertThat(handler.eventType()).isEqualTo("OrderRejected");
    }

    private Notification handleAndCapture(OrderRejectedPayload order) {
        when(payloadReader.read(payloadNode, OrderRejectedPayload.class)).thenReturn(order);
        handler.handle(new EventEnvelope<>(UUID.randomUUID(), "OrderRejected", 1, Instant.now(), payloadNode));
        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(dispatcher).dispatch(captor.capture());
        return captor.getValue();
    }

    private static NotificationMessage compose(Notification notification) {
        return notification.compose(NotificationFixtures.englishTexts());
    }
}
