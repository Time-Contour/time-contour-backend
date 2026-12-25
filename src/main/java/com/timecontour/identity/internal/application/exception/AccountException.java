package com.timecontour.identity.internal.application.exception;

public class AccountException extends RuntimeException {

    public enum Reason {
        INVALID_INPUT,
        UNAUTHENTICATED,
        EMAIL_ALREADY_USED
    }

    private final Reason reason;

    public AccountException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}
