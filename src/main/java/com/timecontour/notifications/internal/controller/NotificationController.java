package com.timecontour.notifications.internal.controller;

import com.timecontour.notifications.api.NotificationView;
import com.timecontour.notifications.internal.service.NotificationApplicationService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    private final NotificationApplicationService notificationService;

    /**
     * Возвращает ресурсы, доступные текущему пользователю.
     */
    @GetMapping
    public ResponseEntity<List<NotificationView>> list(@AuthenticationPrincipal UUID userId) {
        return ResponseEntity.ok(notificationService.listForUser(userId));
    }

    /**
     * Помечает уведомление прочитанным после проверки его принадлежности пользователю.
     */
    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<Void> markRead(@AuthenticationPrincipal UUID userId,
                                         @PathVariable UUID notificationId) {
        notificationService.markRead(userId, notificationId);
        return ResponseEntity.noContent().build();
    }
}
