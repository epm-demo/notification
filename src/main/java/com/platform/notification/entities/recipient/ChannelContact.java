package com.platform.notification.entities.recipient;

public sealed interface ChannelContact permits EmailContact, TelegramContact {

    boolean isDeliverable();
}
