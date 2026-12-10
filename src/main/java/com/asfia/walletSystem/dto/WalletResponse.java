package com.asfia.walletSystem.dto;

import com.asfia.walletSystem.enums.WalletStatus;

import java.math.BigDecimal;

public record WalletResponse(

        Long id,
        Long userId,
        String userEmail,
        BigDecimal balance,
        WalletStatus status
) {}
