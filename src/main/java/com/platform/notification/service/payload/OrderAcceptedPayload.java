package com.platform.notification.service.payload;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record OrderAcceptedPayload(
        @NotBlank String sourceOrderId,
        @NotNull UUID clientId,
        @NotEmpty List<@NotNull @Valid OrderLinePayload> lines) {

    public BigDecimal totalAmount() {
        return lines.stream()
                .map(OrderLinePayload::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
