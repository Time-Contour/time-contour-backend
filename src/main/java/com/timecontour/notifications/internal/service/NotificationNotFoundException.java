package com.timecontour.notifications.internal.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class NotificationNotFoundException extends RuntimeException {
    /**
     * Создаёт исключение для отсутствующего или недоступного уведомления.
     */
    public NotificationNotFoundException() {
        super("Уведомление не найдено.");
    }
}
