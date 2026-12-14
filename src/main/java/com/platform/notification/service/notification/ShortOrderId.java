package com.platform.notification.service.notification;

public final class ShortOrderId {

    private static final int LENGTH = 8;

    private ShortOrderId() {}

    public static String of(String sourceOrderId) {
        return sourceOrderId.substring(Math.max(0, sourceOrderId.length() - LENGTH));
    }
}
