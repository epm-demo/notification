package com.platform.notification.event.orderaccepted;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import com.platform.notification.service.notification.Notification;
import com.platform.notification.service.notification.NotificationDispatcher;
import com.platform.notification.service.notification.NotificationTexts;
import com.platform.notification.service.notification.OrderAcceptedNotification;
import com.platform.notification.service.payload.EventReference;
import com.platform.notification.support.NotificationFixtures;
import com.platform.notification.support.PayloadReading;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderAcceptedHandlerTest {

    private static final UUID ORDER_ID = UUID.fromString("e4f7c2a9-1b3d-4e6f-8a0c-5d9b2f7e1c34");
    private static final String SOURCE_ORDER_ID = "a1b2c3d4-5e6f-4a7b-8c9d-0e1f2a3b4c5d";
    private static final UUID CLIENT_ID = UUID.fromString("5d2b7e64-0c1f-4a8e-b3f9-7a6c2e9d1b40");
    private static final String PAYLOAD = """
            {
              "orderId": "%s",
              "sourceOrderId": "%s",
              "clientId": "%s",
              "lines": [
                {"quantity": "2", "unitPrice": "10200.00"},
                {"quantity": "1.5", "unitPrice": "100.00"}
              ]
            }
            """.formatted(ORDER_ID, SOURCE_ORDER_ID, CLIENT_ID);

    private final NotificationTexts texts = NotificationFixtures.englishTexts();

    @Mock
    private NotificationDispatcher dispatcher;

    private OrderAcceptedHandler handler;

    @BeforeEach
    void setUp() {
        handler = new OrderAcceptedHandler(PayloadReading.reader(), dispatcher);
    }

    @Test
    void handle_shouldDispatchOrderSummaryWithShortSourceOrderId_whenPayloadIsValid() {
        handler.handle(PayloadReading.envelope("OrderAccepted", PAYLOAD));

        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(dispatcher).dispatch(captor.capture(), any());
        var expected = new OrderAcceptedNotification(CLIENT_ID, "2a3b4c5d", 2, new BigDecimal("20550.00"));
        assertThat(captor.getValue().clientId()).isEqualTo(CLIENT_ID);
        assertThat(captor.getValue().compose(texts)).isEqualTo(expected.compose(texts));
    }

    @Test
    void handle_shouldDispatchWithEnvelopeEventIdAndType_whenPayloadIsValid() {
        handler.handle(PayloadReading.envelope("OrderAccepted", PAYLOAD));

        verify(dispatcher).dispatch(any(), eq(new EventReference(PayloadReading.EVENT_ID, "OrderAccepted")));
    }
}
