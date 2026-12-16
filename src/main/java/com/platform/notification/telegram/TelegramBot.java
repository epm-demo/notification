package com.platform.notification.telegram;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.stereotype.Component;

@Component
public class TelegramBot {

    private final AtomicReference<Optional<ActiveBot>> active = new AtomicReference<>(Optional.empty());

    public Optional<ActiveBot> active() {
        return active.get();
    }

    public boolean isActive() {
        return active.get().isPresent();
    }

    void activate(ActiveBot bot) {
        active.set(Optional.of(bot));
    }

    void deactivate() {
        active.set(Optional.empty());
    }

    public void deactivateIfCurrent(ActiveBot bot) {
        active.updateAndGet(current -> current.filter(activeBot -> !activeBot.equals(bot)));
    }
}
