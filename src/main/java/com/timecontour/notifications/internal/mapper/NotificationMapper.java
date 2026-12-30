package com.timecontour.notifications.internal.mapper;

import com.timecontour.notifications.api.NotificationView;
import com.timecontour.notifications.internal.entity.UserNotification;
import com.timecontour.notifications.internal.entity.NotificationKind;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import com.timecontour.shared.MapStructConfig;
import org.mapstruct.Mapper;

@Mapper(config = MapStructConfig.class)
public interface NotificationMapper {
    /**
     * Преобразует уведомление в DTO ответа.
     */
    @Mapping(target = "kind", source = "kind", qualifiedByName = "wireKind")
    NotificationView toView(UserNotification notification);

    /**
     * Возвращает исходное строковое значение типа для API.
     */
    @Named("wireKind")
    default String wireKind(NotificationKind kind) {
        return kind == null ? null : kind.value();
    }
}
