package com.timecontour.construction.internal.application.port.out;

import com.timecontour.construction.internal.domain.RiskDecision;

import java.util.List;
import java.util.UUID;

public interface RiskDecisionStore {

    List<RiskDecision> findByProjectIdOrderByCreatedAtDesc(UUID projectId);

    <S extends RiskDecision> S save(S decision);

    <S extends RiskDecision> S saveAndFlush(S decision);

    int clearResponsibleAssignments(UUID userId);
}
