package com.platform.notification.service.payload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.platform.notification.event.UnprocessableEventException;
import com.platform.notification.support.PayloadReading;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReportReadyPayloadTest {

    private static final String CLIENT_ID = "5d2b7e64-0c1f-4a8e-b3f9-7a6c2e9d1b40";
    private static final String DOWNLOAD_URL = "https://reports.example.com/7a2e9c41.pdf?signature=abc";

    @Test
    void read_shouldReturnPayload_whenPayloadHasExtraFields() {
        var json = ("{\"reportId\":\"%s\",\"clientId\":\"%s\",\"downloadUrl\":\"%s\","
                + "\"expiresAt\":\"2026-12-08T09:15:30Z\",\"format\":\"pdf\"}")
                .formatted(UUID.randomUUID(), CLIENT_ID, DOWNLOAD_URL);

        var payload = PayloadReading.read(json, ReportReadyPayload.class);

        assertThat(payload).isEqualTo(new ReportReadyPayload(
                UUID.fromString(CLIENT_ID), DOWNLOAD_URL, Instant.parse("2026-12-08T09:15:30Z")));
    }

    @Test
    void read_shouldThrowUnprocessable_whenDownloadUrlIsNotHttp() {
        var json = report("ftp://reports.example.com/r.pdf", "\"2026-12-08T09:15:30Z\"");

        assertThatThrownBy(() -> PayloadReading.read(json, ReportReadyPayload.class))
                .isInstanceOf(UnprocessableEventException.class)
                .hasMessageContaining("downloadUrl");
    }

    @Test
    void read_shouldThrowUnprocessable_whenExpiryIsMissing() {
        var json = report(DOWNLOAD_URL, "null");

        assertThatThrownBy(() -> PayloadReading.read(json, ReportReadyPayload.class))
                .isInstanceOf(UnprocessableEventException.class)
                .hasMessageContaining("expiresAt");
    }

    private static String report(String downloadUrl, String expiresAtJson) {
        return "{\"clientId\":\"%s\",\"downloadUrl\":\"%s\",\"expiresAt\":%s}"
                .formatted(CLIENT_ID, downloadUrl, expiresAtJson);
    }
}
