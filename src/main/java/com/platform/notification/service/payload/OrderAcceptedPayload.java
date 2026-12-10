package com.platform.notification.service.payload;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record OrderAcceptedPayload(
        @NotNull UUID orderId,
        @NotNull UUID clientId,
        @NotNull @Pattern(regexp = "[A-Z]{3}") String currency,
        @NotEmpty List<@NotNull @Valid OrderLinePayload> lines) {

    public BigDecimal totalAmount() {
        return lines.stream()
                .map(OrderLinePayload::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
