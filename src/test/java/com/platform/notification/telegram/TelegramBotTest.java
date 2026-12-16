package com.platform.notification.telegram;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TelegramBotTest {

    private static final ActiveBot BOT = new ActiveBot(new BotToken("111:first-token"), "first_bot");
    private static final ActiveBot OTHER_BOT = new ActiveBot(new BotToken("222:second-token"), "second_bot");

    private final TelegramBot telegramBot = new TelegramBot();

    @Test
    void active_shouldBeEmpty_whenNeverActivated() {
        assertThat(telegramBot.active()).isEmpty();
        assertThat(telegramBot.isActive()).isFalse();
    }

    @Test
    void deactivateIfCurrent_shouldDeactivate_whenSameBot() {
        telegramBot.activate(BOT);

        telegramBot.deactivateIfCurrent(new ActiveBot(new BotToken("111:first-token"), "first_bot"));

        assertThat(telegramBot.isActive()).isFalse();
    }

    @Test
    void deactivateIfCurrent_shouldKeepNewerBot_whenStaleBotGiven() {
        telegramBot.activate(OTHER_BOT);

        telegramBot.deactivateIfCurrent(BOT);

        assertThat(telegramBot.active()).contains(OTHER_BOT);
    }

    @Test
    void links_shouldPointToBot_whenBuilt() {
        assertThat(BOT.link()).hasToString("https://t.me/first_bot");
        assertThat(BOT.startLink("ABCD1234")).hasToString("https://t.me/first_bot?start=ABCD1234");
    }

    @Test
    void toString_shouldNotRevealToken_whenBotPrinted() {
        assertThat(BOT.toString()).doesNotContain("first-token");
        assertThat(new IncomingMessage(1, "Jane", "secret code")).hasToString("IncomingMessage[redacted]");
    }
}
