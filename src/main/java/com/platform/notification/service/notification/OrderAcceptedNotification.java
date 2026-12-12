package com.platform.notification.service.notification;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.UUID;

public class OrderAcceptedNotification extends Notification {

    private static final String SUBJECT_KEY = "notification.order-accepted.subject";
    private static final String BODY_KEY = "notification.order-accepted.body";
    private static final int AMOUNT_SCALE = 2;

    private final String orderReference;
    private final int lineCount;
    private final BigDecimal totalAmount;

    public OrderAcceptedNotification(
            UUID clientId, String orderReference, int lineCount, BigDecimal totalAmount) {
        super(NotificationKind.ORDER_ACCEPTED, clientId);
        this.orderReference = Objects.requireNonNull(orderReference, "orderReference");
        this.lineCount = lineCount;
        this.totalAmount = Objects.requireNonNull(totalAmount, "totalAmount");
    }

    @Override
    public NotificationMessage compose(NotificationTexts texts) {
        return new NotificationMessage(
                texts.resolve(SUBJECT_KEY, orderReference),
                texts.resolve(BODY_KEY, orderReference, Integer.toString(lineCount), formattedTotal()));
    }

    private String formattedTotal() {
        return totalAmount.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP).toPlainString();
    }
}
