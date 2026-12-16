package com.platform.notification.service.telegram;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.notification.entities.recipient.Channel;
import com.platform.notification.entities.recipient.Recipient;
import com.platform.notification.entities.telegram.LinkStatus;
import com.platform.notification.entities.telegram.TelegramLink;
import com.platform.notification.repositories.RecipientRepository;
import com.platform.notification.service.notification.NotificationTexts;
import com.platform.notification.telegram.ActiveBot;
import com.platform.notification.telegram.BotToken;
import com.platform.notification.telegram.IncomingMessage;
import com.platform.notification.telegram.TelegramApiException;
import com.platform.notification.telegram.TelegramBotApi;
import com.platform.notification.telegram.TelegramTransportException;
import com.platform.notification.telegram.TelegramTransportException.FailureKind;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EnrollmentChatHandlerTest {

    private static final BotToken TOKEN = new BotToken("123456789:AAH-fake_Token");
    private static final ActiveBot BOT = new ActiveBot(TOKEN, "epm_bot");
    private static final long CHAT_ID = 555;
    private static final UUID CLIENT_ID = UUID.fromString("00000000-0000-0000-0000-000000000042");
    private static final TelegramLink LINK = new TelegramLink(CLIENT_ID, CHAT_ID, "Jane", LinkStatus.LINKED,
            Instant.EPOCH);

    @Mock
    private TelegramLinkService linkService;

    @Mock
    private EnrollmentAttemptLimiter attemptLimiter;

    @Mock
    private RecipientRepository recipientRepository;

    @Mock
    private TelegramBotApi botApi;

    @Mock
    private NotificationTexts texts;

    @InjectMocks
    private EnrollmentChatHandler handler;

    @Test
    void handle_shouldReplyWithHelp_whenTextIsNotACode() {
        when(texts.resolve("telegram.reply.help")).thenReturn("help");

        handler.handle(BOT, message("/start"));

        verify(botApi).sendMessage(TOKEN, CHAT_ID, "help");
        verify(linkService, never()).linkByCode(any(), any());
    }

    @Test
    void handle_shouldGreetByName_whenStartCommandCarriesValidCode() {
        givenLinked();
        when(recipientRepository.findByClientId(CLIENT_ID))
                .thenReturn(Optional.of(new Recipient(CLIENT_ID, Channel.EMAIL, "a@b.c", "Acme")));
        when(texts.resolve("telegram.reply.linked", "Acme")).thenReturn("linked Acme");

        handler.handle(BOT, message("/start ABCD2345"));

        verify(botApi).sendMessage(TOKEN, CHAT_ID, "linked Acme");
    }

    @Test
    void handle_shouldGreetWithoutName_whenClientUnknown() {
        givenLinked();
        when(recipientRepository.findByClientId(CLIENT_ID)).thenReturn(Optional.empty());
        when(texts.resolve("telegram.reply.linked-unnamed")).thenReturn("linked");

        handler.handle(BOT, message("ABCD-2345"));

        verify(botApi).sendMessage(TOKEN, CHAT_ID, "linked");
    }

    @Test
    void handle_shouldStaySilent_whenChatIsBlocked() {
        when(attemptLimiter.isBlocked(CHAT_ID)).thenReturn(true);

        handler.handle(BOT, message("ABCD2345"));

        verify(linkService, never()).linkByCode(any(), any());
        verify(botApi, never()).sendMessage(any(), anyLong(), anyString());
    }

    @Test
    void handle_shouldReplyInvalid_whenCodeRejected() {
        givenRejected(false);
        when(texts.resolve("telegram.reply.invalid-code")).thenReturn("invalid");

        handler.handle(BOT, message("ABCD2345"));

        verify(botApi).sendMessage(TOKEN, CHAT_ID, "invalid");
    }

    @Test
    void handle_shouldReplyTooManyAttempts_whenRejectionBlocksChat() {
        givenRejected(true);
        when(texts.resolve("telegram.reply.too-many-attempts")).thenReturn("slow down");

        handler.handle(BOT, message("ABCD2345"));

        verify(botApi).sendMessage(TOKEN, CHAT_ID, "slow down");
    }

    @Test
    void handle_shouldStaySilent_whenReplayedCodeAfterRecentLink() {
        givenRejected(false);
        when(linkService.wasLinkedRecently(CHAT_ID)).thenReturn(true);

        handler.handle(BOT, message("ABCD2345"));

        verify(botApi, never()).sendMessage(any(), anyLong(), anyString());
    }

    @Test
    void handle_shouldSwallowReplyFailure_whenTelegramRejectsReply() {
        when(texts.resolve("telegram.reply.help")).thenReturn("help");
        doThrow(new TelegramApiException("sendMessage", 403, "Forbidden", 0))
                .when(botApi)
                .sendMessage(TOKEN, CHAT_ID, "help");

        handler.handle(BOT, message("hello"));

        verify(botApi).sendMessage(TOKEN, CHAT_ID, "help");
    }

    @Test
    void handle_shouldSwallowReplyFailure_whenConnectionFails() {
        when(texts.resolve("telegram.reply.help")).thenReturn("help");
        doThrow(new TelegramTransportException("sendMessage", FailureKind.TIMEOUT, "timed out"))
                .when(botApi)
                .sendMessage(TOKEN, CHAT_ID, "help");

        handler.handle(BOT, message("hello"));

        verify(botApi).sendMessage(TOKEN, CHAT_ID, "help");
    }

    private void givenLinked() {
        when(linkService.linkByCode(any(EnrollmentCode.class), any()))
                .thenReturn(Optional.of(LINK));
    }

    private void givenRejected(boolean isNowBlocked) {
        when(linkService.linkByCode(any(EnrollmentCode.class), any())).thenReturn(Optional.empty());
        when(attemptLimiter.recordFailure(CHAT_ID)).thenReturn(isNowBlocked);
    }

    private static IncomingMessage message(String text) {
        return new IncomingMessage(CHAT_ID, "Jane", text);
    }
}
