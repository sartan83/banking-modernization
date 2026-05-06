package com.banking.model.enums;

public enum TransactionStatus {
    PASS("pass"),
    PROGRESSING("progressing"),
    FAILED("failed");

    private final String value;

    TransactionStatus(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }
}
