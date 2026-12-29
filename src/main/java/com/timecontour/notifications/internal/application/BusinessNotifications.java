package com.timecontour.notifications.internal.application;

import com.timecontour.projects.api.ProjectMemberAssigned;
import com.timecontour.tasks.api.TaskAssigned;
import com.timecontour.risks.api.RiskDetected;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
class BusinessNotifications {
    private final Delivery delivery;

    @TransactionalEventListener
    void membership(ProjectMemberAssigned e) {
        delivery.send(e.eventId(),e.projectId(),e.userId(),"Изменилось ваше назначение в проекте","success");
    }

    @TransactionalEventListener
    void task(TaskAssigned e) {
        delivery.send(e.eventId(),e.projectId(),e.userId(),"Вам назначена задача","success");
    }

    @TransactionalEventListener
    void risk(RiskDetected e) {
        delivery.send(e.eventId(),e.projectId(),e.userId(),"Обнаружен новый риск или выросла критичность","error");
    }
}
