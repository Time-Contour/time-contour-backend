package com.timecontour.notifications.internal.application;

public class NotificationNotFoundException extends RuntimeException {
    public NotificationNotFoundException() {
        super("Уведомление не найдено.");
    }
}