package com.platform.notification.event.orderrejected;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.notification.service.exceptions.RecipientNotFoundException;
import com.platform.notification.service.notification.Notification;
import com.platform.notification.service.notification.NotificationDispatcher;
import com.platform.notification.service.notification.NotificationMessage;
import com.platform.notification.service.notification.NotificationTexts;
import com.platform.notification.service.notification.OrderRejectedNotification;
import com.platform.notification.service.payload.EventReference;
import com.platform.notification.support.NotificationFixtures;
import com.platform.notification.support.PayloadReading;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderRejectedHandlerTest {

    private static final EventReference EVENT = new EventReference(PayloadReading.EVENT_ID, "OrderRejected");

    private static final UUID ORDER_ID = UUID.fromString("e4f7c2a9-1b3d-4e6f-8a0c-5d9b2f7e1c34");
    private static final UUID CLIENT_ID = UUID.fromString("5d2b7e64-0c1f-4a8e-b3f9-7a6c2e9d1b40");
    private static final String SOURCE_ORDER_ID = "a1b2c3d4-5e6f-4a7b-8c9d-0e1f2a3b4c5d";
    private static final String SHORT_ORDER_ID = "2a3b4c5d";

    private final NotificationTexts texts = NotificationFixtures.englishTexts();

    @Mock
    private NotificationDispatcher dispatcher;

    private OrderRejectedHandler handler;

    @BeforeEach
    void setUp() {
        handler = new OrderRejectedHandler(PayloadReading.reader(), dispatcher);
    }

    @Test
    void handle_shouldDispatchShortSourceOrderIdAndReason_whenOrderIdPresent() {
        handle("\"%s\"".formatted(ORDER_ID), "\"Late\"");

        var dispatched = capturedDispatch();
        var expected = new OrderRejectedNotification(CLIENT_ID, SHORT_ORDER_ID, "Late");
        assertThat(dispatched.clientId()).isEqualTo(CLIENT_ID);
        assertThat(compose(dispatched)).isEqualTo(expected.compose(texts));
    }

    @Test
    void handle_shouldDispatchWithoutReason_whenReasonAbsent() {
        handle("\"%s\"".formatted(ORDER_ID), "null");

        var expected = new OrderRejectedNotification(CLIENT_ID, SHORT_ORDER_ID);
        assertThat(compose(capturedDispatch())).isEqualTo(expected.compose(texts));
    }

    @Test
    void handle_shouldPropagateRecipientNotFound_whenOrderIdPresentAndRecipientUnknown() {
        var failure = new RecipientNotFoundException(CLIENT_ID);
        doThrow(failure).when(dispatcher).dispatch(any(), any());

        assertThatThrownBy(() -> handle("\"%s\"".formatted(ORDER_ID), "null")).isSameAs(failure);
    }

    @Test
    void handle_shouldDispatchShortSourceOrderIdToKnownRecipient_whenOrderIdAbsent() {
        when(dispatcher.dispatchIfRecipientKnown(any(), any())).thenReturn(true);

        handle("null", "\"Unknown product\"");

        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(dispatcher).dispatchIfRecipientKnown(captor.capture(), any());
        var expected = new OrderRejectedNotification(CLIENT_ID, SHORT_ORDER_ID, "Unknown product");
        assertThat(compose(captor.getValue())).isEqualTo(expected.compose(texts));
    }

    @Test
    void handle_shouldDispatchWithEnvelopeEventIdAndType_whenOrderIdPresent() {
        handle("\"%s\"".formatted(ORDER_ID), "null");

        verify(dispatcher).dispatch(any(), eq(EVENT));
    }

    @Test
    void handle_shouldDispatchIfKnownWithEnvelopeEventIdAndType_whenOrderIdAbsent() {
        when(dispatcher.dispatchIfRecipientKnown(any(), any())).thenReturn(true);

        handle("null", "null");

        verify(dispatcher).dispatchIfRecipientKnown(any(), eq(EVENT));
    }

    private void handle(String orderIdJson, String reasonJson) {
        var payload = """
                {"orderId":%s,"sourceOrderId":"%s","clientId":"%s","reason":%s}"""
                .formatted(orderIdJson, SOURCE_ORDER_ID, CLIENT_ID, reasonJson);
        handler.handle(PayloadReading.envelope("OrderRejected", payload));
    }

    private Notification capturedDispatch() {
        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(dispatcher).dispatch(captor.capture(), any());
        return captor.getValue();
    }

    private NotificationMessage compose(Notification notification) {
        return notification.compose(texts);
    }
}
