package com.timecontour.notifications.internal.controller;

import com.timecontour.notifications.internal.dto.NotificationFeed;
import com.timecontour.notifications.internal.service.NotificationApplicationService;

import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    private final NotificationApplicationService notificationApplicationService;

    /**
     * Возвращает страницу уведомлений текущего пользователя и число непрочитанных записей.
     */
    @GetMapping
    public ResponseEntity<NotificationFeed> list(@AuthenticationPrincipal UUID userId, @RequestParam(required = false) Integer page) {
        return ResponseEntity.ok(notificationApplicationService.listForUser(userId, page));
    }

    /**
     * Помечает уведомление прочитанным после проверки его принадлежности пользователю.
     */
    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<Void> markRead(@AuthenticationPrincipal UUID userId,
                                         @PathVariable UUID notificationId) {
        notificationApplicationService.markRead(userId, notificationId);
        return ResponseEntity.noContent().build();
    }
}
