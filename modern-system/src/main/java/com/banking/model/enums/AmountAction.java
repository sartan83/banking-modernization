package com.banking.model.enums;

public enum AmountAction {
    DEBIT("debit"),
    CREDIT("credit");

    private final String value;

    AmountAction(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }

    public static AmountAction fromValue(String value) {
        for (AmountAction action : values()) {
            if (action.value.equalsIgnoreCase(value)) {
                return action;
            }
        }
        throw new IllegalArgumentException("Unknown amount action: " + value);
    }
}
