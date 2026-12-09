package com.platform.notification.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.notification.service.notification.Notification;
import com.platform.notification.service.notification.NotificationDispatcher;
import com.platform.notification.service.notification.NotificationKind;
import com.platform.notification.service.payload.EventEnvelope;
import com.platform.notification.service.payload.OrderAcceptedPayload;
import com.platform.notification.service.payload.OrderLinePayload;
import com.platform.notification.support.NotificationFixtures;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class OrderAcceptedHandlerTest {

    @Mock
    private EventPayloadReader payloadReader;

    @Mock
    private NotificationDispatcher dispatcher;

    @InjectMocks
    private OrderAcceptedHandler handler;

    @Test
    void handle_shouldDispatchNotification_whenPayloadIsValid() {
        var payloadNode = JsonMapper.builder().build().readTree("{\"currency\":\"KZT\"}");
        var clientId = UUID.randomUUID();
        var orderId = UUID.randomUUID();
        var order = new OrderAcceptedPayload(orderId, clientId, "KZT", List.of(
                new OrderLinePayload("2", "10200.00"),
                new OrderLinePayload("3", "50.00")));
        when(payloadReader.read(payloadNode, OrderAcceptedPayload.class)).thenReturn(order);

        handler.handle(new EventEnvelope<JsonNode>(UUID.randomUUID(), "OrderAccepted", 1, Instant.now(), payloadNode));

        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(dispatcher).dispatch(captor.capture());
        var notification = captor.getValue();
        assertThat(notification.kind()).isEqualTo(NotificationKind.ORDER_ACCEPTED);
        assertThat(notification.clientId()).isEqualTo(clientId);
        assertThat(notification.compose(NotificationFixtures.englishTexts()).body())
                .contains(orderId.toString())
                .contains("Lines: 2")
                .contains("Total: 20550.00 KZT");
    }

    @Test
    void eventType_shouldBeOrderAccepted() {
        assertThat(handler.eventType()).isEqualTo("OrderAccepted");
    }
}
