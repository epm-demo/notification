package com.platform.notification.event.reportready;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import com.platform.notification.service.notification.Notification;
import com.platform.notification.service.notification.NotificationDispatcher;
import com.platform.notification.service.notification.NotificationTexts;
import com.platform.notification.service.notification.ReportReadyNotification;
import com.platform.notification.service.payload.EventReference;
import com.platform.notification.support.NotificationFixtures;
import com.platform.notification.support.PayloadReading;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReportReadyHandlerTest {

    private static final UUID REPORT_ID = UUID.fromString("2a6c8e0f-4b1d-4f3a-9c5e-7d9b1f3a5c7e");
    private static final UUID CLIENT_ID = UUID.fromString("5d2b7e64-0c1f-4a8e-b3f9-7a6c2e9d1b40");
    private static final String DOWNLOAD_URL = "https://reports.example.com/7a2e9c41.pdf?signature=abc";
    private static final Instant EXPIRES_AT = Instant.parse("2026-12-08T09:15:30Z");
    private static final String PAYLOAD = """
            {"reportId":"%s","clientId":"%s","downloadUrl":"%s","expiresAt":"%s"}"""
            .formatted(REPORT_ID, CLIENT_ID, DOWNLOAD_URL, EXPIRES_AT);

    private final NotificationTexts texts = NotificationFixtures.englishTexts();

    @Mock
    private NotificationDispatcher dispatcher;

    private ReportReadyHandler handler;

    @BeforeEach
    void setUp() {
        handler = new ReportReadyHandler(PayloadReading.reader(), dispatcher);
    }

    @Test
    void handle_shouldDispatchDownloadLinkToClient_whenPayloadIsValid() {
        handler.handle(PayloadReading.envelope("ReportReady", PAYLOAD));

        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(dispatcher).dispatch(captor.capture(), any());
        var expected = new ReportReadyNotification(CLIENT_ID, DOWNLOAD_URL, EXPIRES_AT);
        assertThat(captor.getValue().clientId()).isEqualTo(CLIENT_ID);
        assertThat(captor.getValue().compose(texts)).isEqualTo(expected.compose(texts));
    }

    @Test
    void handle_shouldDispatchWithEnvelopeEventIdAndType_whenPayloadIsValid() {
        handler.handle(PayloadReading.envelope("ReportReady", PAYLOAD));

        verify(dispatcher).dispatch(any(), eq(new EventReference(PayloadReading.EVENT_ID, "ReportReady")));
    }
}
