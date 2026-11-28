package com.asfia.walletSystem.dto;

public record AuthResponse(

        String token,
        String email,
        String role
) {
}
