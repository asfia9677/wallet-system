package com.asfia.walletSystem.exception;

public class WalletNotFoundException extends RuntimeException {

    public WalletNotFoundException() {
        super("Wallet not found.");
    }
}
