package com.platform.notification.entities.recipient;

import com.platform.notification.entities.telegram.LinkStatus;
import java.time.Instant;

public record TelegramContact(long chatId, String chatName, LinkStatus status, Instant linkedAt)
        implements
            ChannelContact {

    public boolean isLinked() {
        return status == LinkStatus.LINKED;
    }

    @Override
    public String toString() {
        return "TelegramContact[status=%s]".formatted(status);
    }
}
