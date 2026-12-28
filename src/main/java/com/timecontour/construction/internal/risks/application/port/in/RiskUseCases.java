package com.timecontour.construction.internal.risks.application.port.in;

import com.timecontour.construction.internal.risks.dto.RiskAnalysisView;
import com.timecontour.construction.internal.risks.dto.RiskDecisionRequest;
import com.timecontour.construction.internal.risks.dto.RiskDecisionView;
import com.timecontour.construction.internal.works.dto.WorkView;

import java.util.List;
import java.util.UUID;

public interface RiskUseCases {

    List<WorkView> listRisks(UUID projectId);

    RiskAnalysisView analyzeRisk(UUID projectId, UUID workId, UUID actorId);

    RiskDecisionView createRiskDecision(
            UUID projectId,
            UUID workId,
            UUID actorId,
            RiskDecisionRequest request
    );
}
