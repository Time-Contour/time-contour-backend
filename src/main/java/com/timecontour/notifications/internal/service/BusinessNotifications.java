package com.timecontour.notifications.internal.service;

import com.timecontour.notifications.internal.entity.NotificationKind;

import com.timecontour.projects.api.ProjectMemberAssigned;
import com.timecontour.risks.api.RiskDetected;
import com.timecontour.tasks.api.TaskAssigned;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
class BusinessNotifications {
    private final Delivery notificationDelivery;

    /**
     * Обрабатывает событие назначения участника проекта после завершения транзакции.
     */
    @TransactionalEventListener
    void membership(ProjectMemberAssigned e) {
        notificationDelivery.send(e.eventId(), e.projectId(), e.userId(), "Изменилось ваше назначение в проекте", NotificationKind.SUCCESS);
    }

    /**
     * Обрабатывает событие назначения исполнителя задачи после завершения транзакции.
     */
    @TransactionalEventListener
    void task(TaskAssigned e) {
        notificationDelivery.send(e.eventId(), e.projectId(), e.userId(), "Вам назначена задача", NotificationKind.SUCCESS);
    }

    /**
     * Обрабатывает событие обнаружения риска после завершения транзакции.
     */
    @TransactionalEventListener
    void risk(RiskDetected e) {
        notificationDelivery.send(e.eventId(), e.projectId(), e.userId(), "Обнаружен новый риск или выросла критичность", NotificationKind.ERROR);
    }
}
