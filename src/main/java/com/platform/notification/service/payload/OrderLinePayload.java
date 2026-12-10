package com.platform.notification.service.payload;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;

public record OrderLinePayload(
        @NotNull @Pattern(regexp = DecimalString.PATTERN) String quantity,
        @NotNull @Pattern(regexp = DecimalString.PATTERN) String unitPrice) {

    public BigDecimal amount() {
        return new BigDecimal(quantity).multiply(new BigDecimal(unitPrice));
    }
}
