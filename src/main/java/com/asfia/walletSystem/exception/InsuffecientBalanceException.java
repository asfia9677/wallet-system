package com.asfia.walletSystem.exception;

public class InsuffecientBalanceException extends RuntimeException{

    public InsuffecientBalanceException() {
        super("Insuffecient balance.");
    }
}
