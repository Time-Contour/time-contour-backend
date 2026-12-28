package com.timecontour.construction.internal.application;

import com.timecontour.construction.internal.persistence.DepartmentTaskRepository;
import com.timecontour.construction.internal.persistence.ProjectMemberRepository;
import com.timecontour.construction.internal.persistence.RiskDecisionRepository;
import com.timecontour.construction.internal.persistence.WorkItemRepository;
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
    private final ProjectMemberRepository projectMemberRepository;
    private final WorkItemRepository workItemRepository;
    private final DepartmentTaskRepository departmentTaskRepository;
    private final RiskDecisionRepository riskDecisionRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = false)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onUserDeleted(UserDeleted event) {
        projectMemberRepository.deleteAllByUserId(event.userId());
        workItemRepository.clearResponsibleAssignments(event.userId());
        workItemRepository.clearBrigadierAssignments(event.userId());
        departmentTaskRepository.clearAssignees(event.userId());
        riskDecisionRepository.clearResponsibleAssignments(event.userId());
    }
}
