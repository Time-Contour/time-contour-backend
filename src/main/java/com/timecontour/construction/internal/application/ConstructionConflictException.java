package com.timecontour.construction.internal.application;

public class ConstructionConflictException extends RuntimeException {

    public ConstructionConflictException(String message) {
        super(message);
    }

    public ConstructionConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
