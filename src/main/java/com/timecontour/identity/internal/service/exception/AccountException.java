package com.timecontour.identity.internal.service.exception;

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

    /**
     * Returns the account failure reason.
     */
    public Reason getReason() {
        return reason;
    }
}
