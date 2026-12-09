package com.platform.notification.service.payload;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.Instant;
import java.util.UUID;

public record ReportReadyPayload(
        @NotNull UUID clientId,
        @NotNull @Pattern(regexp = "https?://\\S+") String downloadUrl,
        @NotNull Instant expiresAt) {}
