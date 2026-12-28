package com.timecontour.assistant.internal.application;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.PAYLOAD_TOO_LARGE)
public class AssistantRequestTooLargeException extends RuntimeException {
    public AssistantRequestTooLargeException() {
        super("История диалога слишком большая. Начните новый диалог.");
    }
}