package com.platform.notification.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.entities.telegram.LinkStatus;
import com.platform.notification.entities.telegram.TelegramLink;
import com.platform.notification.repositories.LoginLinkRepository;
import com.platform.notification.repositories.TelegramLinkRepository;
import com.platform.notification.support.Caller;
import com.platform.notification.support.IntegrationTest;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

class SettingsApiIT extends IntegrationTest {

    private static final String ALL_EMAIL = """
            {"items":[{"type":"ORDER_ACCEPTED","channel":"EMAIL"},{"type":"ORDER_REJECTED","channel":"EMAIL"},\
            {"type":"REPORT_READY","channel":"EMAIL"}]}""";
    private static final String TELEGRAM_FOR_ACCEPTED = """
            {"items":[{"type":"ORDER_ACCEPTED","channel":"TELEGRAM"},{"type":"ORDER_REJECTED","channel":"EMAIL"},\
            {"type":"REPORT_READY","channel":"EMAIL"}]}""";

    @Autowired
    private LoginLinkRepository loginLinks;

    @Autowired
    private TelegramLinkRepository telegramLinks;

    @Test
    void settings_shouldAnswer401_whenNoToken() {
        assertThat(mvc.get().uri("/settings").exchange()).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void health_shouldStayOpen_whenNoToken() {
        assertThat(mvc.get().uri("/actuator/health").exchange()).hasStatusOk();
    }

    @Test
    void types_shouldAnswer403WithUnknownCaller_whenLoginIsNotLinked() {
        var stranger = new Caller(UUID.randomUUID(), UUID.randomUUID().toString());

        var response = mvc.get().uri("/types").with(stranger.token()).exchange();

        assertThat(response).hasStatus(HttpStatus.FORBIDDEN)
                .bodyJson()
                .extractingPath("$.type")
                .isEqualTo("urn:epm-demo:notification:problem:unknown-caller");
    }

    @Test
    void settings_shouldAnswer403WithAmbiguousCaller_whenLoginIsLinkedToTwoClients() {
        var caller = registerCaller();
        loginLinks.save(caller.subject(), UUID.randomUUID());

        var response = mvc.get().uri("/settings").with(caller.token()).exchange();

        assertThat(response).hasStatus(HttpStatus.FORBIDDEN)
                .bodyJson()
                .extractingPath("$.type")
                .isEqualTo("urn:epm-demo:notification:problem:ambiguous-caller");
    }

    @Test
    void types_shouldListEveryTypeWithName_whenCallerKnown() {
        var response = mvc.get().uri("/types").with(registerCaller().token()).exchange();

        assertThat(response).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                [{"code":"ORDER_ACCEPTED","name":"Order accepted"},{"code":"ORDER_REJECTED","name":"Order rejected"},\
                {"code":"REPORT_READY","name":"Sales report ready"}]""");
    }

    @Test
    void channels_shouldListOnlyEmail_whenTelegramIsOff() {
        var response = mvc.get().uri("/channels").with(registerCaller().token()).exchange();

        assertThat(response).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                [{"code":"EMAIL","name":"Email"}]""");
    }

    @Test
    void channels_shouldListTelegram_whenBotIsOnAndChatLinked() {
        var caller = registerCaller();
        linkChat(caller);
        turnTelegramOn("100200300:FAKE-token-for-tests");

        var response = mvc.get().uri("/channels").with(caller.token()).exchange();

        assertThat(response).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                [{"code":"EMAIL","name":"Email"},{"code":"TELEGRAM","name":"Telegram"}]""");
    }

    @Test
    void channels_shouldListOnlyEmail_whenBotIsOnButChatNotLinked() {
        var caller = registerCaller();
        turnTelegramOn("100200300:FAKE-token-for-tests");

        var response = mvc.get().uri("/channels").with(caller.token()).exchange();

        assertThat(response).hasStatusOk().bodyJson().extractingPath("$.length()").isEqualTo(1);
    }

    @Test
    void settings_shouldDefaultToEmailForEveryType_whenNothingStored() {
        var response = mvc.get().uri("/settings").with(registerCaller().token()).exchange();

        assertThat(response).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"items":[\
                {"type":"ORDER_ACCEPTED","channel":"EMAIL","preferredChannel":"EMAIL","fallback":false},\
                {"type":"ORDER_REJECTED","channel":"EMAIL","preferredChannel":"EMAIL","fallback":false},\
                {"type":"REPORT_READY","channel":"EMAIL","preferredChannel":"EMAIL","fallback":false}]}""");
    }

    @Test
    void updateSettings_shouldAnswer409AndStoreNothing_whenChannelNotReady() {
        var caller = registerCaller();

        var response = put(caller, TELEGRAM_FOR_ACCEPTED);

        assertThat(response).hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .extractingPath("$.type")
                .isEqualTo("urn:epm-demo:notification:problem:channel-not-ready");
        assertThat(mvc.get().uri("/settings").with(caller.token()).exchange())
                .bodyJson()
                .extractingPath("$.items[0].preferredChannel")
                .isEqualTo("EMAIL");
    }

    @Test
    void updateSettings_shouldStoreTelegram_whenChannelReady() {
        var caller = registerCaller();
        linkChat(caller);
        turnTelegramOn("100200300:FAKE-token-for-tests");

        var response = put(caller, TELEGRAM_FOR_ACCEPTED);

        assertThat(response).hasStatusOk().bodyJson().extractingPath("$.items[0].channel").isEqualTo("TELEGRAM");
    }

    @Test
    void settings_shouldReportFallback_whenPreferredTelegramStopsBeingReady() {
        var caller = registerCaller();
        linkChat(caller);
        turnTelegramOn("100200300:FAKE-token-for-tests");
        put(caller, TELEGRAM_FOR_ACCEPTED);
        botSecret.delete();
        refreshBotToken();

        var response = mvc.get().uri("/settings").with(caller.token()).exchange();

        assertThat(response).hasStatusOk()
                .bodyJson()
                .extractingPath("$.items[0]")
                .isEqualTo(Map.of(
                        "type", "ORDER_ACCEPTED", "channel", "EMAIL", "preferredChannel", "TELEGRAM", "fallback",
                        true));
    }

    @Test
    void updateSettings_shouldAnswer400_whenTypeMissing() {
        var response = put(registerCaller(), """
                {"items":[{"type":"ORDER_ACCEPTED","channel":"EMAIL"}]}""");

        assertThat(response).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.type")
                .isEqualTo("urn:epm-demo:notification:problem:missing-type");
    }

    @Test
    void updateSettings_shouldAnswer400_whenTypeRepeated() {
        var response = put(registerCaller(), """
                {"items":[{"type":"ORDER_ACCEPTED","channel":"EMAIL"},{"type":"ORDER_ACCEPTED","channel":"EMAIL"},\
                {"type":"ORDER_REJECTED","channel":"EMAIL"},{"type":"REPORT_READY","channel":"EMAIL"}]}""");

        assertThat(response).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.type")
                .isEqualTo("urn:epm-demo:notification:problem:duplicate-type");
    }

    @Test
    void updateSettings_shouldAnswer400_whenItemsEmpty() {
        var response = put(registerCaller(), "{\"items\":[]}");

        assertThat(response).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.type")
                .isEqualTo("urn:epm-demo:notification:problem:invalid-body-field");
    }

    @Test
    void updateSettings_shouldAnswer400_whenChannelUnknown() {
        var response = put(registerCaller(), """
                {"items":[{"type":"ORDER_ACCEPTED","channel":"SMS"}]}""");

        assertThat(response).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.type")
                .isEqualTo("urn:epm-demo:notification:problem:unreadable-body");
    }

    @Test
    void updateSettings_shouldChangeOnlyCallersSettings_whenTwoClientsExist() {
        var owner = registerCaller();
        var other = registerCaller();
        linkChat(owner);
        turnTelegramOn("100200300:FAKE-token-for-tests");

        put(owner, TELEGRAM_FOR_ACCEPTED);

        assertThat(mvc.get().uri("/settings").with(other.token()).exchange())
                .bodyJson()
                .extractingPath("$.items[0].preferredChannel")
                .isEqualTo("EMAIL");
    }

    @Test
    void updateSettings_shouldStoreEmail_whenEveryTypeChoosesEmail() {
        var caller = registerCaller();

        assertThat(put(caller, ALL_EMAIL)).hasStatusOk();
    }

    private MvcTestResult put(Caller caller, String body) {
        return mvc.put()
                .uri("/settings")
                .with(caller.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();
    }

    private void linkChat(Caller caller) {
        var chatId = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
        telegramLinks.save(new TelegramLink(caller.clientId(), chatId, "Jane Doe", LinkStatus.LINKED, Instant.now()));
    }
}
