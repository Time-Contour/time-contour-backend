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
     * Checks the membership and reporting constraints.
     */
    @TransactionalEventListener
    void membership(ProjectMemberAssigned e) {
        delivery.send(e.eventId(), e.projectId(), e.userId(), "Изменилось ваше назначение в проекте", "success");
    }

    /**
     * Loads the task from the supplied project context.
     */
    @TransactionalEventListener
    void task(TaskAssigned e) {
        delivery.send(e.eventId(), e.projectId(), e.userId(), "Вам назначена задача", "success");
    }

    /**
     * Loads the risk identified by the request.
     */
    @TransactionalEventListener
    void risk(RiskDetected e) {
        delivery.send(e.eventId(), e.projectId(), e.userId(), "Обнаружен новый риск или выросла критичность", "error");
    }
}
