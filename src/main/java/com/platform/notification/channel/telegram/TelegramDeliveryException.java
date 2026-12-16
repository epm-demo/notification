package com.platform.notification.channel.telegram;

public class TelegramDeliveryException extends RuntimeException {

    public TelegramDeliveryException(String reason) {
        super(reason);
    }

    public TelegramDeliveryException(RuntimeException cause) {
        super(cause.getMessage(), cause);
    }
}
