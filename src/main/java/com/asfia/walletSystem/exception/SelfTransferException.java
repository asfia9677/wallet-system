package com.asfia.walletSystem.exception;

public class SelfTransferException extends RuntimeException {

    public SelfTransferException() {
        super("You cannot transfer to your own wallet.");
    }
}
