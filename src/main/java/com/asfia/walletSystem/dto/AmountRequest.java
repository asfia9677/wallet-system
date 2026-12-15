package com.asfia.walletSystem.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record AmountRequest(
        @NotNull(message = "Amount is required")
        @DecimalMin
                (value = "0.01",
                        message = "Amount must be greater than 0.")
        @Digits(integer = 13, fraction = 2,
                message = "Amount can have at most 2 decimal places")
        BigDecimal amount
) {
}
