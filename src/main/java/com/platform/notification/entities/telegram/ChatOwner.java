package com.platform.notification.entities.telegram;

import java.time.Instant;
import java.util.UUID;

public record ChatOwner(UUID clientId, Instant linkedAt) {}
