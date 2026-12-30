package com.timecontour.identity.internal.service.exception;

public class AccountException extends RuntimeException {

    public enum Reason {
        INVALID_INPUT,
        UNAUTHENTICATED,
        EMAIL_ALREADY_USED
    }

    private final Reason reason;

    /**
     * Создаёт исключение учётной записи с машинной причиной и сообщением для клиента.
     */
    public AccountException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    /**
     * Возвращает причину ошибки учётной записи.
     */
    public Reason getReason() {
        return reason;
    }
}
