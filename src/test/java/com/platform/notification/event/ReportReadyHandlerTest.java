package com.platform.notification.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.notification.service.notification.Notification;
import com.platform.notification.service.notification.NotificationDispatcher;
import com.platform.notification.service.notification.NotificationKind;
import com.platform.notification.service.payload.EventEnvelope;
import com.platform.notification.service.payload.ReportReadyPayload;
import com.platform.notification.support.NotificationFixtures;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class ReportReadyHandlerTest {

    @Mock
    private EventPayloadReader payloadReader;

    @Mock
    private NotificationDispatcher dispatcher;

    @InjectMocks
    private ReportReadyHandler handler;

    @Test
    void handle_shouldDispatchNotification_whenPayloadIsValid() {
        var payloadNode = JsonMapper.builder().build().readTree("{\"reportId\":\"r\"}");
        var clientId = UUID.randomUUID();
        var downloadUrl = "https://reports.example.com/7a2e9c41.pdf?signature=abc";
        var report = new ReportReadyPayload(clientId, downloadUrl, Instant.parse("2026-12-08T09:15:30Z"));
        when(payloadReader.read(payloadNode, ReportReadyPayload.class)).thenReturn(report);

        handler.handle(new EventEnvelope<JsonNode>(UUID.randomUUID(), "ReportReady", 1, Instant.now(), payloadNode));

        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(dispatcher).dispatch(captor.capture());
        var notification = captor.getValue();
        assertThat(notification.kind()).isEqualTo(NotificationKind.REPORT_READY);
        assertThat(notification.clientId()).isEqualTo(clientId);
        assertThat(notification.compose(NotificationFixtures.englishTexts()).body())
                .contains(downloadUrl)
                .contains("2026-12-08T09:15:30Z");
    }

    @Test
    void eventType_shouldBeReportReady() {
        assertThat(handler.eventType()).isEqualTo("ReportReady");
    }
}
