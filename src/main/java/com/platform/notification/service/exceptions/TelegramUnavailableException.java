package com.platform.notification.service.exceptions;

public class TelegramUnavailableException extends CodedException {

    public TelegramUnavailableException() {
        super("error.service-unavailable.telegram-unavailable");
    }
}
