package com.platform.notification.entities.recipient;

public record EmailContact(String address) implements ChannelContact {

    @Override
    public boolean isDeliverable() {
        return true;
    }

    @Override
    public String toString() {
        return "EmailContact[redacted]";
    }
}
