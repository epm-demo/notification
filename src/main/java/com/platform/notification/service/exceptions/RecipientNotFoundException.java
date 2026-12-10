package com.platform.notification.service.exceptions;

import java.util.UUID;

public class RecipientNotFoundException extends RuntimeException {

    private final UUID clientId;

    public RecipientNotFoundException(UUID clientId) {
        super("No recipient for client %s".formatted(clientId));
        this.clientId = clientId;
    }

    public UUID clientId() {
        return clientId;
    }
}
