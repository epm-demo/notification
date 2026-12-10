package com.platform.notification.service.notification;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.UUID;

public class OrderAcceptedNotification extends Notification {

    private static final String SUBJECT_KEY = "notification.order-accepted.subject";
    private static final String BODY_KEY = "notification.order-accepted.body";
    private static final int AMOUNT_SCALE = 2;

    private final UUID orderId;
    private final int lineCount;
    private final BigDecimal totalAmount;
    private final String currency;

    public OrderAcceptedNotification(
            UUID clientId, UUID orderId, int lineCount, BigDecimal totalAmount, String currency) {
        super(NotificationKind.ORDER_ACCEPTED, clientId);
        this.orderId = Objects.requireNonNull(orderId, "orderId");
        this.lineCount = lineCount;
        this.totalAmount = Objects.requireNonNull(totalAmount, "totalAmount");
        this.currency = Objects.requireNonNull(currency, "currency");
    }

    @Override
    public NotificationMessage compose(NotificationTexts texts) {
        var order = orderId.toString();
        return new NotificationMessage(
                texts.resolve(SUBJECT_KEY, order),
                texts.resolve(BODY_KEY, order, Integer.toString(lineCount), formattedTotal(), currency));
    }

    private String formattedTotal() {
        return totalAmount.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP).toPlainString();
    }
}
