package com.platform.notification.event.reportready;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.notification.support.EventMessages;
import com.platform.notification.support.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReportReadyConsumerIT extends IntegrationTest {

    private static final String EXPIRES_AT = "2026-12-08T09:15:30Z";

    @Test
    void consume_shouldEmailDownloadLink_whenReportReady() {
        var clientId = UUID.randomUUID().toString();
        var address = EventMessages.uniqueAddress(clientId);
        var downloadUrl = downloadUrl();
        putEmailRecipient(clientId, address);

        bus.publish("ReportReady", reportReady(clientId, downloadUrl, ""));

        var email = awaitEmailTo(address);
        assertThat(email.subject()).isEqualTo("Your sales report is ready");
        assertThat(email.body()).isEqualTo("Your sales report is ready. Download it here:\n"
                + downloadUrl + "\nThe link is valid until " + EXPIRES_AT + ".");
    }

    @Test
    void consume_shouldEmailDownloadLink_whenPayloadHasExtraFields() {
        var clientId = UUID.randomUUID().toString();
        var address = EventMessages.uniqueAddress(clientId);
        var downloadUrl = downloadUrl();
        putEmailRecipient(clientId, address);

        bus.publish("ReportReady", reportReady(clientId, downloadUrl, ",\"format\":\"pdf\",\"pages\":12"));

        assertThat(awaitEmailTo(address).body()).contains(downloadUrl).contains(EXPIRES_AT);
    }

    private static String downloadUrl() {
        return "https://reports.example.com/" + UUID.randomUUID() + ".pdf?signature=abc";
    }

    private static String reportReady(String clientId, String downloadUrl, String extraFields) {
        return EventMessages.envelope("ReportReady",
                "{\"reportId\":\"%s\",\"clientId\":\"%s\",\"downloadUrl\":\"%s\",\"expiresAt\":\"%s\"%s}"
                        .formatted(UUID.randomUUID(), clientId, downloadUrl, EXPIRES_AT, extraFields));
    }
}
