package com.timecontour.construction.internal.application.port.in;

import com.timecontour.construction.internal.dto.RiskAnalysisView;
import com.timecontour.construction.internal.dto.RiskDecisionRequest;
import com.timecontour.construction.internal.dto.RiskDecisionView;
import com.timecontour.construction.internal.dto.WorkView;

import java.util.List;
import java.util.UUID;

public interface RiskUseCases {

    List<WorkView> listRisks(UUID projectId);

    RiskAnalysisView analyzeRisk(UUID projectId, UUID workId);

    RiskDecisionView createRiskDecision(
            UUID projectId,
            UUID workId,
            UUID actorId,
            RiskDecisionRequest request
    );
}
