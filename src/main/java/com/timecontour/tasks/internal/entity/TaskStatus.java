package com.timecontour.tasks.internal.entity;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Допустимые бизнес-статусы задачи, включая значения из предыдущих версий.
 */
public enum TaskStatus {
    OPEN,
    PLANNED,
    READY,
    IN_PROGRESS,
    BLOCKED,
    IN_REVIEW,
    ON_REVIEW,
    ACCEPTED,
    COMPLETED;

    /**
     * Преобразует значение API в статус задачи.
     *
     * @throws ResponseStatusException если значение отсутствует или неизвестно
     */
    public static TaskStatus parse(String value) {
        if (value != null) {
            try {
                return valueOf(value);
            } catch (IllegalArgumentException exception) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Недопустимый статус задачи.", exception);
            }
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Недопустимый статус задачи.");
    }
}
