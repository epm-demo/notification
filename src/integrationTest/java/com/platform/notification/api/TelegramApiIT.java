package com.platform.notification.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.jayway.jsonpath.JsonPath;
import com.platform.notification.entities.telegram.TelegramLink;
import com.platform.notification.repositories.EnrollmentCodeRepository;
import com.platform.notification.repositories.TelegramLinkRepository;
import com.platform.notification.service.telegram.EnrollmentCode;
import com.platform.notification.support.Caller;
import com.platform.notification.support.FakeTelegram;
import com.platform.notification.support.IntegrationTest;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

class TelegramApiIT extends IntegrationTest {

    private static final String TOKEN = "100200300:FAKE-token-for-tests";

    @Autowired
    private TelegramLinkRepository telegramLinks;

    @Autowired
    private EnrollmentCodeRepository enrollmentCodes;

    @Test
    void getTelegram_shouldReportUnavailable_whenBotIsOff() {
        var response = mvc.get().uri("/telegram").with(registerCaller().token()).exchange();

        assertThat(response).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"available":false,"linked":false}""");
    }

    @Test
    void enroll_shouldAnswer503_whenBotIsOff() {
        var response = mvc.post().uri("/telegram/enroll").with(registerCaller().token()).exchange();

        assertThat(response).hasStatus(HttpStatus.SERVICE_UNAVAILABLE)
                .bodyJson()
                .extractingPath("$.type")
                .isEqualTo("urn:epm-demo:notification:problem:telegram-unavailable");
    }

    @Test
    void enroll_shouldReturnCodeAndStartLink_whenBotIsOn() {
        turnTelegramOn(TOKEN);

        var response = mvc.post().uri("/telegram/enroll").with(registerCaller().token()).exchange();

        assertThat(response).hasStatus(HttpStatus.CREATED);
        var body = content(response);
        String code = JsonPath.read(body, "$.code");
        assertThat(code).matches("[0-9A-Z]{4}-[0-9A-Z]{4}");
        assertThat((String) JsonPath.read(body, "$.botUsername")).isEqualTo(FakeTelegram.BOT_USERNAME);
        assertThat((String) JsonPath.read(body, "$.botLink"))
                .isEqualTo("https://t.me/" + FakeTelegram.BOT_USERNAME + "?start=" + code.replace("-", ""));
    }

    @Test
    void enroll_shouldLinkChat_whenCodeSentToBot() {
        turnTelegramOn(TOKEN);
        var caller = registerCaller();
        var chatId = newChatId();

        telegram.pushPrivateMessage(chatId, "/start " + enroll(caller));

        assertThat(awaitLink(caller)).get().extracting(TelegramLink::chatId).isEqualTo(chatId);
        assertThat(mvc.get().uri("/telegram").with(caller.token()).exchange())
                .bodyJson()
                .extractingPath("$.chatName")
                .isEqualTo("Jane Doe");
        await().until(() -> !telegram.calls("sendMessage").isEmpty());
    }

    @Test
    void enroll_shouldNotLinkSecondChat_whenCodeReused() {
        turnTelegramOn(TOKEN);
        var caller = registerCaller();
        var code = enroll(caller);
        var firstChat = newChatId();
        telegram.pushPrivateMessage(firstChat, code);
        awaitLink(caller);

        telegram.pushPrivateMessage(newChatId(), code);

        await().until(() -> telegram.calls("sendMessage").size() >= 2);
        assertThat(telegramLinks.find(caller.clientId())).get().extracting(TelegramLink::chatId).isEqualTo(firstChat);
        assertThat(telegram.calls("sendMessage").getLast().body()).contains("This code is not valid");
    }

    @Test
    void enroll_shouldNotLinkChat_whenCodeExpired() {
        turnTelegramOn(TOKEN);
        var caller = registerCaller();
        var code = EnrollmentCode.generate(ThreadLocalRandom.current());
        enrollmentCodes.replace(caller.clientId(), code.hash(), Instant.now().minusSeconds(1));

        telegram.pushPrivateMessage(newChatId(), code.display());

        await().until(() -> !telegram.calls("sendMessage").isEmpty());
        assertThat(telegramLinks.find(caller.clientId())).isEmpty();
    }

    @Test
    void enroll_shouldInvalidatePreviousCode_whenEnrolledAgain() {
        turnTelegramOn(TOKEN);
        var caller = registerCaller();
        var firstCode = enroll(caller);
        enroll(caller);

        telegram.pushPrivateMessage(newChatId(), firstCode);

        await().until(() -> !telegram.calls("sendMessage").isEmpty());
        assertThat(telegramLinks.find(caller.clientId())).isEmpty();
    }

    @Test
    void enroll_shouldIgnoreGroupChats_whenCodeSentInGroup() {
        turnTelegramOn(TOKEN);
        var caller = registerCaller();
        var code = enroll(caller);
        telegram.pushMessage(-newChatId(), "group", code);
        var privateChat = newChatId();

        telegram.pushPrivateMessage(privateChat, code);

        assertThat(awaitLink(caller)).get().extracting(TelegramLink::chatId).isEqualTo(privateChat);
    }

    @Test
    void unlink_shouldRemoveLink_whenLinked() {
        turnTelegramOn(TOKEN);
        var caller = registerCaller();
        telegram.pushPrivateMessage(newChatId(), enroll(caller));
        awaitLink(caller);

        var response = mvc.delete().uri("/telegram").with(caller.token()).exchange();

        assertThat(response).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri("/telegram").with(caller.token()).exchange())
                .bodyJson()
                .extractingPath("$.linked")
                .isEqualTo(false);
    }

    @Test
    void unlink_shouldLeaveOtherClientsLink_whenAnotherClientCalls() {
        turnTelegramOn(TOKEN);
        var owner = registerCaller();
        telegram.pushPrivateMessage(newChatId(), enroll(owner));
        awaitLink(owner);

        mvc.delete().uri("/telegram").with(registerCaller().token()).exchange();

        assertThat(telegramLinks.find(owner.clientId())).isPresent();
    }

    @Test
    void enroll_shouldMoveChatToNewClient_whenChatEnrollsForAnotherClient() {
        turnTelegramOn(TOKEN);
        var first = registerCaller();
        var second = registerCaller();
        var chatId = newChatId();
        telegram.pushPrivateMessage(chatId, enroll(first));
        awaitLink(first);

        telegram.pushPrivateMessage(chatId, enroll(second));

        awaitLink(second);
        assertThat(telegramLinks.find(first.clientId())).isEmpty();
    }

    private String enroll(Caller caller) {
        var response = mvc.post().uri("/telegram/enroll").with(caller.token()).exchange();
        return JsonPath.read(content(response), "$.code");
    }

    private static String content(MvcTestResult response) {
        return new String(response.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    private Optional<TelegramLink> awaitLink(Caller caller) {
        return await().atMost(DELIVERY_TIMEOUT)
                .pollInterval(POLL_INTERVAL)
                .until(() -> telegramLinks.find(caller.clientId()), Optional::isPresent);
    }

    private static long newChatId() {
        return ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE / 2);
    }
}
