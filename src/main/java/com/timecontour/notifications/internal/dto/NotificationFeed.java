package com.timecontour.notifications.internal.dto;

import com.timecontour.notifications.api.NotificationView;

import java.util.List;

/**
 * Страница уведомлений и общий счётчик непрочитанных записей.
 */
public record NotificationFeed(List<NotificationView> items, long total, long unread) {
}
