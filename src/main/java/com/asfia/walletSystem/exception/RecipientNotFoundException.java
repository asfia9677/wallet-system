package com.asfia.walletSystem.exception;

public class RecipientNotFoundException extends RuntimeException {

    public RecipientNotFoundException() {
        super("Recipient wallet not found.");
    }
}
