package com.asfia.walletSystem.exception;

public class InsufficientBalanceException extends RuntimeException{

    public InsufficientBalanceException() {
        super("Insuffecient balance.");
    }
}
