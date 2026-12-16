package com.platform.notification.telegram;

import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.time.Duration;
import org.springframework.stereotype.Component;

@Component
public class TelegramUpdatePoller {

    private static final String THREAD_NAME = "telegram-poller";
    private static final Duration STOP_WAIT = Duration.ofSeconds(5);

    private final PollCollaborators collaborators;
    private final Clock clock;
    private Thread pollingThread;

    public TelegramUpdatePoller(TelegramBotApi botApi, IncomingMessageHandler messageHandler, TelegramBot telegramBot,
            Clock clock) {
        this.collaborators = new PollCollaborators(botApi, messageHandler, telegramBot);
        this.clock = clock;
    }

    public synchronized void start(ActiveBot bot) {
        stop();
        var session = new PollSession(bot, collaborators, new PollBackoff(clock));
        pollingThread = Thread.ofPlatform().name(THREAD_NAME).daemon(true).start(() -> pollUntilStopped(session));
    }

    @PreDestroy
    public synchronized void stop() {
        if (pollingThread == null) {
            return;
        }
        pollingThread.interrupt();
        awaitTermination(pollingThread);
        pollingThread = null;
    }

    public synchronized boolean isPolling() {
        return pollingThread != null && pollingThread.isAlive();
    }

    private static void pollUntilStopped(PollSession session) {
        var step = session.pollOnce();
        while (step.shouldContinue() && pause(step.pause())) {
            step = session.pollOnce();
        }
    }

    private static boolean pause(Duration pause) {
        try {
            Thread.sleep(pause);
            return !Thread.currentThread().isInterrupted();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private static void awaitTermination(Thread thread) {
        try {
            thread.join(STOP_WAIT);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
