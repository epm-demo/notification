package com.platform.notification.service.payload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.platform.notification.event.UnprocessableEventException;
import com.platform.notification.support.PayloadReading;
import java.time.Instant;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class ReportReadyPayloadTest {

    private static final UUID REPORT_ID = UUID.fromString("2a6c8e0f-4b1d-4f3a-9c5e-7d9b1f3a5c7e");
    private static final UUID CLIENT_ID = UUID.fromString("5d2b7e64-0c1f-4a8e-b3f9-7a6c2e9d1b40");
    private static final String DOWNLOAD_URL = "https://reports.example.com/7a2e9c41.pdf?signature=abc";
    private static final String EXPIRES_AT = "2026-12-08T09:15:30Z";
    private static final String VALID_PAYLOAD = """
            {"reportId":"%s","clientId":"%s","downloadUrl":"%s","expiresAt":"%s","format":"pdf"}"""
            .formatted(REPORT_ID, CLIENT_ID, DOWNLOAD_URL, EXPIRES_AT);

    @Test
    void read_shouldReturnPayload_whenPayloadHasExtraFields() {
        var payload = PayloadReading.read(VALID_PAYLOAD, ReportReadyPayload.class);

        assertThat(payload).isEqualTo(new ReportReadyPayload(CLIENT_ID, DOWNLOAD_URL, Instant.parse(EXPIRES_AT)));
    }

    @ParameterizedTest
    @MethodSource("invalidBodies")
    void read_shouldThrowUnprocessable_whenRequiredFieldIsInvalid(String json) {
        assertThatThrownBy(() -> PayloadReading.read(json, ReportReadyPayload.class))
                .isInstanceOf(UnprocessableEventException.class);
    }

    private static Stream<Named<String>> invalidBodies() {
        return Stream.of(
                Named.of("download URL not HTTP", VALID_PAYLOAD.replace("https://", "ftp://")),
                Named.of("expiry missing", VALID_PAYLOAD.replace("\"" + EXPIRES_AT + "\"", "null")));
    }
}
