package com.platform.notification.service.exceptions;

public class AmbiguousCallerException extends CodedException {

    public AmbiguousCallerException() {
        super("error.forbidden.ambiguous-caller");
    }
}
