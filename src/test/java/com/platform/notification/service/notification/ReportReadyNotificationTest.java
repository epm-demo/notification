package com.platform.notification.service.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.support.NotificationFixtures;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReportReadyNotificationTest {

    private final NotificationTexts texts = NotificationFixtures.englishTexts();

    @Test
    void compose_shouldIncludeDownloadLinkAndExpiry_whenReportReady() {
        var downloadUrl = "https://reports.example.com/7a2e9c41.pdf?signature=abc";
        var notification = new ReportReadyNotification(
                UUID.randomUUID(), downloadUrl, Instant.parse("2026-12-08T09:15:30Z"));

        var message = notification.compose(texts);

        assertThat(message.subject()).isEqualTo("Your sales report is ready");
        assertThat(message.body()).isEqualTo("Your sales report is ready. Download it here:\n"
                + downloadUrl + "\nThe link is valid until 2026-12-08T09:15:30Z.");
    }
}
