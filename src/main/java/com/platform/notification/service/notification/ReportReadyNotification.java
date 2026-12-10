package com.platform.notification.service.notification;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class ReportReadyNotification extends Notification {

    private static final String SUBJECT_KEY = "notification.report-ready.subject";
    private static final String BODY_KEY = "notification.report-ready.body";

    private final String downloadUrl;
    private final Instant expiresAt;

    public ReportReadyNotification(UUID clientId, String downloadUrl, Instant expiresAt) {
        super(NotificationKind.REPORT_READY, clientId);
        this.downloadUrl = Objects.requireNonNull(downloadUrl, "downloadUrl");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
    }

    @Override
    public NotificationMessage compose(NotificationTexts texts) {
        return new NotificationMessage(
                texts.resolve(SUBJECT_KEY),
                texts.resolve(BODY_KEY, downloadUrl, expiresAt.toString()));
    }
}
