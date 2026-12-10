package com.platform.notification.logging;

public enum LogEvent {
    RECIPIENT_SAVED,
    RECIPIENT_NOT_FOUND,

    NOTIFICATION_SENT,
    ORDER_REJECTION_SKIPPED,

    QUEUE_MESSAGE_UNPROCESSABLE,
    QUEUE_MESSAGE_FAILED
}
