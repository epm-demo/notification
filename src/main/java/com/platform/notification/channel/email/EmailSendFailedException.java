package com.platform.notification.channel.email;

import java.util.UUID;
import software.amazon.awssdk.services.sesv2.model.SesV2Exception;

public class EmailSendFailedException extends RuntimeException {

    public EmailSendFailedException(UUID clientId, SesV2Exception sesFailure) {
        super("SES did not send the email for client %s: %s, status %d, request %s".formatted(
                clientId,
                sesFailure.getClass().getSimpleName(),
                sesFailure.statusCode(),
                sesFailure.requestId()));
    }
}
