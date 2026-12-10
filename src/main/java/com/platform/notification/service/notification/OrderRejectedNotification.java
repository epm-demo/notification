package com.platform.notification.service.notification;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class OrderRejectedNotification extends Notification {

    private static final String SUBJECT_KEY = "notification.order-rejected.subject";
    private static final String BODY_KEY = "notification.order-rejected.body";
    private static final String BODY_WITH_REASON_KEY = "notification.order-rejected.body-with-reason";

    private final String orderReference;
    private final String bodyKey;
    private final List<String> bodyArguments;

    public OrderRejectedNotification(UUID clientId, String orderReference) {
        this(clientId, orderReference, BODY_KEY, List.of(orderReference));
    }

    public OrderRejectedNotification(UUID clientId, String orderReference, String reason) {
        this(clientId, orderReference, BODY_WITH_REASON_KEY, List.of(orderReference, reason));
    }

    private OrderRejectedNotification(
            UUID clientId, String orderReference, String bodyKey, List<String> bodyArguments) {
        super(NotificationKind.ORDER_REJECTED, clientId);
        this.orderReference = Objects.requireNonNull(orderReference, "orderReference");
        this.bodyKey = bodyKey;
        this.bodyArguments = bodyArguments;
    }

    @Override
    public NotificationMessage compose(NotificationTexts texts) {
        return new NotificationMessage(
                texts.resolve(SUBJECT_KEY, orderReference),
                texts.resolve(bodyKey, bodyArguments.toArray()));
    }
}
