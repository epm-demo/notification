package com.platform.notification.service.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.notification.entities.telegram.ChatOwner;
import com.platform.notification.entities.telegram.LinkStatus;
import com.platform.notification.entities.telegram.TelegramLink;
import com.platform.notification.repositories.EnrollmentCodeRepository;
import com.platform.notification.repositories.TelegramLinkRepository;
import com.platform.notification.support.MutableClock;
import com.platform.notification.telegram.IncomingMessage;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TelegramLinkServiceTest {

    private static final Instant NOW = Instant.parse("2026-03-01T12:00:00Z");
    private static final UUID CLIENT_ID = UUID.fromString("00000000-0000-0000-0000-000000000042");
    private static final UUID OTHER_CLIENT_ID = UUID.fromString("00000000-0000-0000-0000-000000000043");
    private static final long CHAT_ID = 555;
    private static final IncomingMessage CHAT = new IncomingMessage(CHAT_ID, "Jane", "ABCD2345");
    private static final EnrollmentCode CODE = EnrollmentCode.parse("ABCD2345").orElseThrow();
    private static final TelegramLink NEW_LINK = new TelegramLink(CLIENT_ID, CHAT_ID, "Jane", LinkStatus.LINKED, NOW);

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
    void linkByCode_shouldReturnEmpty_whenCodeNotConsumed() {
        when(codeRepository.consume(CODE.hash(), NOW)).thenReturn(Optional.empty());

        assertThat(service.linkByCode(CODE, CHAT)).isEmpty();
        verify(linkRepository, never()).save(any());
    }

    @Test
    void linkByCode_shouldSaveLink_whenChatIsNew() {
        givenCodeOf(CLIENT_ID);

        assertThat(service.linkByCode(CODE, CHAT)).contains(NEW_LINK);
        verify(linkRepository).save(NEW_LINK);
        verify(linkRepository, never()).delete(any());
        verify(linkRepository, never()).deleteClientItem(any());
    }

    @Test
    void linkByCode_shouldMoveChat_whenAnotherClientOwnedIt() {
        givenCodeOf(CLIENT_ID);
        when(linkRepository.findChatOwner(CHAT_ID)).thenReturn(Optional.of(new ChatOwner(OTHER_CLIENT_ID, NOW)));

        service.linkByCode(CODE, CHAT);

        verify(linkRepository).deleteClientItem(OTHER_CLIENT_ID);
        verify(linkRepository).save(NEW_LINK);
    }

    @Test
    void linkByCode_shouldKeepOwnerItem_whenSameClientRelinksSameChat() {
        givenCodeOf(CLIENT_ID);
        when(linkRepository.findChatOwner(CHAT_ID)).thenReturn(Optional.of(new ChatOwner(CLIENT_ID, NOW)));
        when(linkRepository.find(CLIENT_ID)).thenReturn(Optional.of(NEW_LINK));

        service.linkByCode(CODE, CHAT);

        verify(linkRepository, never()).deleteClientItem(any());
        verify(linkRepository, never()).delete(any());
    }

    @Test
    void linkByCode_shouldDropPreviousChat_whenClientSwitchesChats() {
        givenCodeOf(CLIENT_ID);
        var previous = new TelegramLink(CLIENT_ID, 777, "Old", LinkStatus.LINKED, NOW.minusSeconds(60));
        when(linkRepository.find(CLIENT_ID)).thenReturn(Optional.of(previous));

        service.linkByCode(CODE, CHAT);

        verify(linkRepository).delete(previous);
        verify(linkRepository).save(NEW_LINK);
    }

    @Test
    void wasLinkedRecently_shouldBeTrueOnlyWithinGrace() {
        when(linkRepository.findChatOwner(CHAT_ID))
                .thenReturn(Optional.of(new ChatOwner(CLIENT_ID, NOW.minus(Duration.ofMinutes(1)))))
                .thenReturn(Optional.of(new ChatOwner(CLIENT_ID, NOW.minus(TelegramLinkService.REPLAY_GRACE))))
                .thenReturn(Optional.empty());

        assertThat(service.wasLinkedRecently(CHAT_ID)).isTrue();
        assertThat(service.wasLinkedRecently(CHAT_ID)).isFalse();
        assertThat(service.wasLinkedRecently(CHAT_ID)).isFalse();
    }

    @Test
    void unlink_shouldDeleteLink_whenLinked() {
        when(linkRepository.find(CLIENT_ID)).thenReturn(Optional.of(NEW_LINK));

        service.unlink(CLIENT_ID);

        verify(linkRepository).delete(NEW_LINK);
    }

    @Test
    void unlink_shouldDoNothing_whenNotLinked() {
        when(linkRepository.find(CLIENT_ID)).thenReturn(Optional.empty());

        service.unlink(CLIENT_ID);

        verify(linkRepository, never()).delete(any());
    }

    @Test
    void markBlocked_shouldSaveBlockedLink_whenLinked() {
        when(linkRepository.find(CLIENT_ID)).thenReturn(Optional.of(NEW_LINK));

        service.markBlocked(CLIENT_ID);

        verify(linkRepository).saveClientItem(NEW_LINK.blocked());
    }

    @Test
    void markBlocked_shouldDoNothing_whenAlreadyBlocked() {
        when(linkRepository.find(CLIENT_ID)).thenReturn(Optional.of(NEW_LINK.blocked()));

        service.markBlocked(CLIENT_ID);

        verify(linkRepository, never()).saveClientItem(any());
    }

    private void givenCodeOf(UUID clientId) {
        when(codeRepository.consume(CODE.hash(), NOW)).thenReturn(Optional.of(clientId));
    }
}
