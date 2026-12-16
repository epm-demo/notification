package com.platform.notification.telegram;

import com.platform.notification.logging.LogEvent;
import java.time.Duration;
import lombok.extern.slf4j.Slf4j;

@Slf4j
class PollSession {

    private final ActiveBot bot;
    private final TelegramBotApi botApi;
    private final IncomingMessageHandler messageHandler;
    private final TelegramBot telegramBot;
    private final PollBackoff backoff;
    private long offset;

    PollSession(ActiveBot bot, PollCollaborators collaborators, PollBackoff backoff) {
        this.bot = bot;
        this.botApi = collaborators.botApi();
        this.messageHandler = collaborators.messageHandler();
        this.telegramBot = collaborators.telegramBot();
        this.backoff = backoff;
    }

    PollStep pollOnce() {
        try {
            var batch = botApi.getUpdates(bot.token(), offset);
            backoff.recovered();
            batch.messages().forEach(this::handleSafely);
            advanceTo(batch.nextOffset());
            return PollStep.continueAfter(Duration.ZERO);
        } catch (TelegramApiException e) {
            return afterApiFailure(e);
        } catch (TelegramTransportException e) {
            return e.isInterrupted() ? PollStep.stop() : PollStep.continueAfter(backoff.failure(e.getMessage()));
        } catch (RuntimeException e) {
            return PollStep.continueAfter(backoff.failure(e.getClass().getSimpleName()));
        }
    }

    private void advanceTo(long nextOffset) {
        offset = Math.max(offset, nextOffset);
    }

    private void handleSafely(IncomingMessage message) {
        try {
            messageHandler.handle(bot, message);
        } catch (RuntimeException e) {
            log.atWarn()
                    .addKeyValue("event", LogEvent.TELEGRAM_UPDATE_FAILED)
                    .addKeyValue("causeType", e.getClass().getSimpleName())
                    .log("A Telegram message could not be handled and is skipped");
        }
    }

    private PollStep afterApiFailure(TelegramApiException e) {
        if (e.isWebhookConflict()) {
            log.atWarn()
                    .addKeyValue("event", LogEvent.TELEGRAM_POLL_WEBHOOK_ACTIVE)
                    .log("The bot has a webhook, so updates are not polled; sending still works");
            return PollStep.stop();
        }
        if (e.isTokenRejected()) {
            telegramBot.deactivateIfCurrent(bot);
            log.atWarn()
                    .addKeyValue("event", LogEvent.TELEGRAM_TOKEN_REJECTED)
                    .addKeyValue("errorCode", e.errorCode())
                    .log("Telegram rejected the bot token; Telegram is unavailable until the secret changes");
            return PollStep.stop();
        }
        if (e.isPollConflict()) {
            return PollStep.continueAfter(backoff.conflict());
        }
        if (e.isRateLimited()) {
            return PollStep.continueAfter(backoff.rateLimited(e.retryAfter()));
        }
        return PollStep.continueAfter(backoff.failure(e.getMessage()));
    }
}
