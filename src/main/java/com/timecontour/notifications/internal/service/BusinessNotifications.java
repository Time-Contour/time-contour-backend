package com.timecontour.notifications.internal.service;

import com.timecontour.projects.api.ProjectMemberAssigned;
import com.timecontour.risks.api.RiskDetected;
import com.timecontour.tasks.api.TaskAssigned;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
class BusinessNotifications {
    private final Delivery delivery;

    /**
     * Обрабатывает событие назначения участника проекта после завершения транзакции.
     */
    @TransactionalEventListener
    void membership(ProjectMemberAssigned e) {
        delivery.send(e.eventId(), e.projectId(), e.userId(), "Изменилось ваше назначение в проекте", "success");
    }

    /**
     * Обрабатывает событие назначения исполнителя задачи после завершения транзакции.
     */
    @TransactionalEventListener
    void task(TaskAssigned e) {
        delivery.send(e.eventId(), e.projectId(), e.userId(), "Вам назначена задача", "success");
    }

    /**
     * Обрабатывает событие обнаружения риска после завершения транзакции.
     */
    @TransactionalEventListener
    void risk(RiskDetected e) {
        delivery.send(e.eventId(), e.projectId(), e.userId(), "Обнаружен новый риск или выросла критичность", "error");
    }
}
