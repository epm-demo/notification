package com.platform.notification.service.payload;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record ClientLoginLinkedPayload(@NotNull UUID clientId, @NotBlank String subjectId) {}
