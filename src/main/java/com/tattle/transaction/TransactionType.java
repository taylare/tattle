package com.tattle.transaction;

public enum TransactionType {
    IN_STORE, ONLINE, ATM;

    /** Online purchases say nothing about where the card physically is. */
    public boolean isInPerson() {
        return this != ONLINE;
    }
}
