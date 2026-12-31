package com.timecontour.notifications.internal.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.timecontour.notifications.internal.dto.NotificationFeed;
import com.timecontour.notifications.internal.dto.NotificationUnreadView;
import com.timecontour.notifications.internal.dto.ReadNotificationsRequest;
import jakarta.validation.Valid;
import com.timecontour.notifications.internal.service.NotificationApplicationService;

import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Уведомления")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    private final NotificationApplicationService notificationApplicationService;

    /**
     * Возвращает страницу уведомлений текущего пользователя и число непрочитанных записей.
     */
    @Operation(summary = "Возвращает страницу уведомлений текущего пользователя и число непрочитанных записей")
    @GetMapping
    public ResponseEntity<NotificationFeed> list(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId, @RequestParam(required = false) Integer page) {
        return ResponseEntity.ok(notificationApplicationService.listForUser(userId, page));
    }

    /** Помечает фактически показанные уведомления пакетом. */
    @Operation(summary = "Помечает фактически показанные уведомления пакетом")
    @PatchMapping("/read")
    public NotificationUnreadView markSeen(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
                                           @Valid @RequestBody ReadNotificationsRequest request) {
        return notificationApplicationService.markSeen(userId, request.ids());
    }

    /**
     * Помечает уведомление прочитанным после проверки его принадлежности пользователю.
     */
    @Operation(summary = "Помечает уведомление прочитанным после проверки его принадлежности пользователю")
    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<Void> markRead(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
                                         @PathVariable UUID notificationId) {
        notificationApplicationService.markRead(userId, notificationId);
        return ResponseEntity.noContent().build();
    }
}
