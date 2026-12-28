package com.timecontour.construction.internal.application.port.out;

import com.timecontour.construction.internal.domain.RiskDecision;

import java.util.List;
import java.util.UUID;

public interface RiskDecisionStore {

    List<RiskDecision> findByProjectIdOrderByCreatedAtDesc(UUID projectId);

    RiskDecision save(RiskDecision decision);

    RiskDecision saveAndFlush(RiskDecision decision);

    int clearResponsibleAssignments(UUID userId);
}
