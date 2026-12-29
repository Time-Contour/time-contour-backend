package com.timecontour.risks.internal.service;

import com.timecontour.ai.api.dto.RiskAnalysisResult;
import com.timecontour.risks.internal.dto.RiskJob;
import java.security.*;
import java.time.*;
import java.util.UUID;

public interface RiskTransactions {
    class BudgetExhausted extends RuntimeException {
    }

    /**
     * Reserves the project analysis budget and prepares a consistent input snapshot.
     */
    RiskJob prepare(UUID project, UUID task);

    /**
     * Stores validated analysis results only if the underlying task facts are still current.
     */
    void commit(RiskJob job, RiskAnalysisResult result);
}
