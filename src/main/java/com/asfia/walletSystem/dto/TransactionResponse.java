package com.asfia.walletSystem.dto;

import com.asfia.walletSystem.enums.TransactionStatus;
import com.asfia.walletSystem.enums.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(
        Long id,
        TransactionType type,
        BigDecimal amount,
        TransactionStatus status,
        LocalDateTime createdAt,
        BigDecimal balanceAfter
) {
}
