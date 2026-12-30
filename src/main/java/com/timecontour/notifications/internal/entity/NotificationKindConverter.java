package com.timecontour.notifications.internal.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Преобразует enum типа уведомления в существующее строковое значение базы данных.
 */
@Converter
public class NotificationKindConverter implements AttributeConverter<NotificationKind, String> {
    /**
     * Сохраняет тип без изменения регистра существующих значений.
     */
    @Override
    public String convertToDatabaseColumn(NotificationKind kind) {
        return kind == null ? null : kind.value();
    }

    /**
     * Восстанавливает тип уведомления из базы данных.
     */
    @Override
    public NotificationKind convertToEntityAttribute(String value) {
        return value == null ? null : NotificationKind.fromValue(value);
    }
}
