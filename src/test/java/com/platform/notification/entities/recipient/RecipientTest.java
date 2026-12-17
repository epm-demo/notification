package com.platform.notification.entities.recipient;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.entities.telegram.LinkStatus;
import com.platform.notification.service.notification.NotificationKind;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RecipientTest {

    private static final UUID CLIENT_ID = UUID.fromString("5d2b7e64-0c1f-4a8e-b3f9-7a6c2e9d1b40");
    private static final EmailContact EMAIL = new EmailContact("jane.doe@example.com");
    private static final TelegramContact TELEGRAM = new TelegramContact(555, "Jane Doe", LinkStatus.LINKED,
            Instant.EPOCH);

    @Test
    void preferredChannel_shouldBeEmail_whenKindHasNoStoredChoice() {
        var recipient = new Recipient(CLIENT_ID, "Acme", Map.of(Channel.EMAIL, EMAIL), NotificationPreferences.none());

        assertThat(recipient.preferredChannel(NotificationKind.ORDER_ACCEPTED)).isEqualTo(Channel.EMAIL);
    }

    @Test
    void preferredChannel_shouldBeStoredChoice_whenKindHasOne() {
        var recipient = new Recipient(CLIENT_ID, "Acme", Map.of(),
                new NotificationPreferences(Map.of(NotificationKind.REPORT_READY, Channel.TELEGRAM)));

        assertThat(recipient.preferredChannel(NotificationKind.REPORT_READY)).isEqualTo(Channel.TELEGRAM);
    }

    @Test
    void contactFor_shouldBeEmpty_whenChannelHasNoContact() {
        var recipient = new Recipient(CLIENT_ID, "Acme", Map.of(Channel.EMAIL, EMAIL), NotificationPreferences.none());

        assertThat(recipient.contactFor(Channel.TELEGRAM)).isEmpty();
    }

    @Test
    void toString_shouldOmitNameAndContacts_whenPrinted() {
        var recipient = new Recipient(CLIENT_ID, "Jane Doe Trading",
                Map.of(Channel.EMAIL, EMAIL, Channel.TELEGRAM, TELEGRAM), NotificationPreferences.none());

        var printed = recipient + " " + EMAIL + " " + TELEGRAM;

        assertThat(printed)
                .contains(CLIENT_ID.toString())
                .contains("EMAIL")
                .doesNotContain("jane.doe@example.com")
                .doesNotContain("Jane Doe")
                .doesNotContain("555");
    }
}
