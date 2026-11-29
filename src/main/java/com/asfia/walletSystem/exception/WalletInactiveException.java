package com.asfia.walletSystem.exception;

public class WalletInactiveException extends RuntimeException {

    public WalletInactiveException() {
        super("Wallet is not active.");
    }
}
