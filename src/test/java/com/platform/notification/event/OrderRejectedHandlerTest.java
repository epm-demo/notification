package com.platform.notification.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.notification.domain.recipient.Channel;
import com.platform.notification.service.notification.Notification;
import com.platform.notification.service.notification.NotificationDispatcher;
import com.platform.notification.service.notification.NotificationKind;
import com.platform.notification.service.notification.NotificationMessage;
import com.platform.notification.service.notification.RecipientNotFoundException;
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
    void handle_shouldFailStrictly_whenOrderIdPresentAndRecipientUnknown() {
        var orderId = UUID.randomUUID();
        var failure = new RecipientNotFoundException(CLIENT_ID, Channel.EMAIL);
        when(payloadReader.read(payloadNode, OrderRejectedPayload.class))
                .thenReturn(new OrderRejectedPayload(orderId, SOURCE_ORDER_ID, CLIENT_ID, null));
        doThrow(failure).when(dispatcher).dispatch(any());

        assertThatThrownBy(() -> handle()).isSameAs(failure);

        verify(dispatcher, never()).dispatchIfRecipientsKnown(any());
    }

    @Test
    void handle_shouldReferenceSourceOrderId_whenOrderIdAbsentAndRecipientKnown() {
        var notification = handleWithoutOrderId("Unknown product", true);

        assertThat(compose(notification).subject()).isEqualTo("Order " + SOURCE_ORDER_ID + " rejected");
        assertThat(compose(notification).body()).contains("Reason: Unknown product");
        verify(dispatcher, never()).dispatch(any());
    }

    @Test
    void handle_shouldDispatchWithoutReason_whenOrderIdAndReasonAbsent() {
        var notification = handleWithoutOrderId(null, true);

        assertThat(compose(notification).body()).isEqualTo("Your order " + SOURCE_ORDER_ID + " has been rejected.");
    }

    @Test
    void handle_shouldNotLogSkip_whenOrderIdAbsentAndRecipientKnown(CapturedOutput output) {
        handleWithoutOrderId("Unknown product", true);

        assertThat(output.getAll()).doesNotContain("ORDER_REJECTION_SKIPPED");
    }

    @Test
    void handle_shouldLogSkipWithoutPersonalData_whenOrderIdAbsentAndRecipientUnknown(CapturedOutput output) {
        handleWithoutOrderId("Unknown client", false);

        assertThat(output.getAll())
                .contains("ORDER_REJECTION_SKIPPED")
                .contains(SOURCE_ORDER_ID)
                .contains(CLIENT_ID.toString())
                .doesNotContain("Unknown client");
        verify(dispatcher, never()).dispatch(any());
    }

    @Test
    void eventType_shouldBeOrderRejected() {
        assertThat(handler.eventType()).isEqualTo("OrderRejected");
    }

    private Notification handleAndCapture(OrderRejectedPayload order) {
        when(payloadReader.read(payloadNode, OrderRejectedPayload.class)).thenReturn(order);
        handle();
        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(dispatcher).dispatch(captor.capture());
        return captor.getValue();
    }

    private Notification handleWithoutOrderId(String reason, boolean isRecipientKnown) {
        when(payloadReader.read(payloadNode, OrderRejectedPayload.class))
                .thenReturn(new OrderRejectedPayload(null, SOURCE_ORDER_ID, CLIENT_ID, reason));
        when(dispatcher.dispatchIfRecipientsKnown(any())).thenReturn(isRecipientKnown);
        handle();
        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(dispatcher).dispatchIfRecipientsKnown(captor.capture());
        return captor.getValue();
    }

    private void handle() {
        handler.handle(new EventEnvelope<>(UUID.randomUUID(), "OrderRejected", 1, Instant.now(), payloadNode));
    }

    private static NotificationMessage compose(Notification notification) {
        return notification.compose(NotificationFixtures.englishTexts());
    }
}
