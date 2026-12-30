package com.timecontour.notifications.internal.entity;

/**
 * Тип уведомления с существующими строковыми значениями базы данных и API.
 */
public enum NotificationKind {
    INFO("info"),
    SUCCESS("success"),
    ERROR("error");

    private final String value;

    /**
     * Сохраняет строковое представление типа.
     */
    NotificationKind(String value) {
        this.value = value;
    }

    /**
     * Возвращает строковое представление типа для хранения и API.
     */
    public String value() {
        return value;
    }

    /**
     * Восстанавливает тип из сохранённого строкового значения.
     */
    public static NotificationKind fromValue(String value) {
        for (NotificationKind kind : values()) {
            if (kind.value.equals(value)) {
                return kind;
            }
        }
        throw new IllegalArgumentException("Неизвестный тип уведомления: " + value);
    }
}
