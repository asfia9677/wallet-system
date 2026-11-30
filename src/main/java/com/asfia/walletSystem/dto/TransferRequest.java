package com.asfia.walletSystem.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record TransferRequest(
        @NotBlank(message = "Recipient email is required.")
        @Email(message = "Recipient email is not valid.")
        String toEmail,

        @NotNull(message = "Amount is required.")
        @DecimalMin(value = "0.01",
                message = "Amount must be greater than 0.")
        @Digits(integer = 13, fraction = 2,
                message = "Amount cannot have at most 2 decimal places.")
        BigDecimal amount
) {
}
