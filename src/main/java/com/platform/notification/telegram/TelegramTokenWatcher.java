package com.platform.notification.telegram;

import com.platform.notification.logging.LogEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class TelegramTokenWatcher {

    private enum TokenState {
        UNKNOWN,
        ABSENT,
        ACTIVE,
        REJECTED
    }

    private final BotTokenSource tokenSource;
    private final TelegramBotApi botApi;
    private final TelegramBot telegramBot;
    private final TelegramUpdatePoller poller;

    private TokenState state = TokenState.UNKNOWN;
    private BotToken settledToken;
    private boolean isUnreadableReported;
    private boolean isActivationFailureReported;

    @Scheduled(fixedDelayString = "${notification.telegram.token-refresh}")
    public synchronized void refresh() {
        try {
            var token = tokenSource.read();
            isUnreadableReported = false;
            token.ifPresentOrElse(this::useToken, this::markAbsent);
        } catch (TokenUnreadableException e) {
            reportUnreadable(e);
        }
    }

    private void useToken(BotToken token) {
        if (token.equals(settledToken)) {
            return;
        }
        turnOff();
        try {
            activate(new ActiveBot(token, botApi.getMe(token)));
        } catch (TelegramApiException e) {
            onActivationRejected(token, e);
        } catch (TelegramTransportException e) {
            reportActivationFailure(e);
        }
    }

    private void activate(ActiveBot bot) {
        telegramBot.activate(bot);
        poller.start(bot);
        settledToken = bot.token();
        state = TokenState.ACTIVE;
        isActivationFailureReported = false;
        log.atInfo()
                .addKeyValue("event", LogEvent.TELEGRAM_ACTIVE)
                .addKeyValue("botUsername", "@" + bot.username())
                .log("Telegram is active");
    }

    private void onActivationRejected(BotToken token, TelegramApiException e) {
        if (!e.isTokenRejected()) {
            reportActivationFailure(e);
            return;
        }
        settledToken = token;
        if (state != TokenState.REJECTED) {
            state = TokenState.REJECTED;
            log.atWarn()
                    .addKeyValue("event", LogEvent.TELEGRAM_TOKEN_REJECTED)
                    .addKeyValue("errorCode", e.errorCode())
                    .log("Telegram rejected the bot token; Telegram is unavailable until the secret changes");
        }
    }

    private void markAbsent() {
        settledToken = null;
        turnOff();
        if (state != TokenState.ABSENT) {
            state = TokenState.ABSENT;
            log.atInfo()
                    .addKeyValue("event", LogEvent.TELEGRAM_TOKEN_ABSENT)
                    .log("The bot token secret is absent or empty; Telegram is unavailable and email is used");
        }
    }

    private void turnOff() {
        poller.stop();
        telegramBot.deactivate();
    }

    private void reportActivationFailure(RuntimeException e) {
        if (!isActivationFailureReported) {
            isActivationFailureReported = true;
            log.atWarn()
                    .addKeyValue("event", LogEvent.TELEGRAM_ACTIVATION_FAILED)
                    .addKeyValue("reason", TokenRedactor.redact(e.getMessage()))
                    .log("getMe failed; Telegram stays unavailable and activation is retried on the next refresh");
        }
    }

    private void reportUnreadable(TokenUnreadableException e) {
        if (!isUnreadableReported) {
            isUnreadableReported = true;
            log.atWarn()
                    .addKeyValue("event", LogEvent.TELEGRAM_TOKEN_UNREADABLE)
                    .addKeyValue("causeType", e.getCause().getClass().getSimpleName())
                    .log("The bot token secret could not be read; the last Telegram state is kept");
        }
    }
}
