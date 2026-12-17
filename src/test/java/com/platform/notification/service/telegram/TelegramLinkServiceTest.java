package com.platform.notification.service.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.notification.entities.recipient.TelegramContact;
import com.platform.notification.entities.telegram.LinkStatus;
import com.platform.notification.repositories.EnrollmentCodeRepository;
import com.platform.notification.repositories.TelegramLinkRepository;
import com.platform.notification.support.MutableClock;
import com.platform.notification.telegram.IncomingMessage;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class TelegramLinkServiceTest {

    private static final Instant NOW = Instant.parse("2026-03-01T12:00:00Z");
    private static final UUID CLIENT_ID = UUID.fromString("00000000-0000-0000-0000-000000000042");
    private static final long CHAT_ID = 555;
    private static final IncomingMessage CHAT = new IncomingMessage(CHAT_ID, "Jane", "ABCD2345");
    private static final EnrollmentCode CODE = EnrollmentCode.parse("ABCD2345").orElseThrow();
    private static final TelegramContact LINKED = new TelegramContact(CHAT_ID, "Jane", LinkStatus.LINKED, NOW);

    @Mock
    private EnrollmentCodeRepository codeRepository;

    @Mock
    private TelegramLinkRepository linkRepository;

    private TelegramLinkService service;

    @BeforeEach
    void setUp() {
        service = new TelegramLinkService(codeRepository, linkRepository, new MutableClock(NOW));
    }

    @Test
    void linkByCode_shouldReturnEmptyAndSaveNothing_whenCodeNotConsumed() {
        when(codeRepository.consume(CODE.hash(), NOW)).thenReturn(Optional.empty());

        assertThat(service.linkByCode(CODE, CHAT)).isEmpty();
        verify(linkRepository, never()).save(any(), any());
    }

    @Test
    void linkByCode_shouldSaveLinkedChatAndReturnClient_whenCodeConsumed() {
        when(codeRepository.consume(CODE.hash(), NOW)).thenReturn(Optional.of(CLIENT_ID));

        assertThat(service.linkByCode(CODE, CHAT)).contains(CLIENT_ID);
        verify(linkRepository).save(CLIENT_ID, LINKED);
    }

    @Test
    void unlink_shouldLogUnlinked_whenChatWasLinked(CapturedOutput output) {
        when(linkRepository.delete(CLIENT_ID)).thenReturn(true);

        service.unlink(CLIENT_ID);

        assertThat(output.getAll()).contains("TELEGRAM_CHAT_UNLINKED");
    }

    @Test
    void unlink_shouldLogNothing_whenNoChatWasLinked(CapturedOutput output) {
        when(linkRepository.delete(CLIENT_ID)).thenReturn(false);

        service.unlink(CLIENT_ID);

        assertThat(output.getAll()).doesNotContain("TELEGRAM_CHAT_UNLINKED");
    }

    @Test
    void markBlocked_shouldLogBlocked_whenThatChatWasLinked(CapturedOutput output) {
        when(linkRepository.markBlocked(CLIENT_ID, CHAT_ID)).thenReturn(true);

        service.markBlocked(CLIENT_ID, CHAT_ID);

        assertThat(output.getAll()).contains("TELEGRAM_CHAT_BLOCKED");
    }

    @Test
    void markBlocked_shouldLogNothing_whenThatChatIsNoLongerLinked(CapturedOutput output) {
        when(linkRepository.markBlocked(CLIENT_ID, CHAT_ID)).thenReturn(false);

        service.markBlocked(CLIENT_ID, CHAT_ID);

        assertThat(output.getAll()).doesNotContain("TELEGRAM_CHAT_BLOCKED");
    }
}
