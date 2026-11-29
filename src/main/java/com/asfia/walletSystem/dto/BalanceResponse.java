package com.asfia.walletSystem.dto;

import java.math.BigDecimal;

public record BalanceResponse(
        BigDecimal balance,
        String status
){
}
