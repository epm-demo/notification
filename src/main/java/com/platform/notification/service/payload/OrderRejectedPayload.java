package com.platform.notification.service.payload;

import com.fasterxml.jackson.annotation.JsonCreator;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Optional;
import java.util.UUID;
import org.springframework.util.StringUtils;

public final class OrderRejectedPayload {

    private final UUID orderId;

    @NotBlank
    private final String sourceOrderId;

    @NotNull
    private final UUID clientId;

    private final String reason;

    @JsonCreator
    public OrderRejectedPayload(UUID orderId, String sourceOrderId, UUID clientId, String reason) {
        this.orderId = orderId;
        this.sourceOrderId = sourceOrderId;
        this.clientId = clientId;
        this.reason = reason;
    }

    public Optional<UUID> orderId() {
        return Optional.ofNullable(orderId);
    }

    public String sourceOrderId() {
        return sourceOrderId;
    }

    public UUID clientId() {
        return clientId;
    }

    public Optional<String> reason() {
        return Optional.ofNullable(reason).filter(StringUtils::hasText);
    }
}
