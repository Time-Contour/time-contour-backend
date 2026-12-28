package com.timecontour.construction.internal.infrastructure.events;

import com.timecontour.construction.internal.projects.application.port.out.ProjectMemberStore;
import com.timecontour.construction.internal.risks.application.port.out.RiskDecisionStore;
import com.timecontour.construction.internal.tasks.application.port.out.DepartmentTaskStore;
import com.timecontour.construction.internal.works.application.port.out.WorkItemStore;
import com.timecontour.identity.api.UserDeleted;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
class UserDeletedListener {
    private final ProjectMemberStore projectMemberRepository;
    private final WorkItemStore workItemRepository;
    private final DepartmentTaskStore departmentTaskRepository;
    private final RiskDecisionStore riskDecisionRepository;

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = false)
    @Transactional(propagation = Propagation.MANDATORY)
    public void onUserDeleted(UserDeleted event) {
        projectMemberRepository.deleteAllByUserId(event.userId());
        workItemRepository.clearResponsibleAssignments(event.userId());
        workItemRepository.clearBrigadierAssignments(event.userId());
        departmentTaskRepository.clearAssignees(event.userId());
        riskDecisionRepository.clearResponsibleAssignments(event.userId());
    }
}
