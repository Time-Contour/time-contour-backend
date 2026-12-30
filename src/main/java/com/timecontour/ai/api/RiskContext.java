package com.timecontour.ai.api;

import com.timecontour.ai.api.dto.RiskTaskFact;
import com.timecontour.ai.api.dto.RiskShiftReportFact;
import java.time.LocalDate;
import java.util.*;

public record RiskContext(String revision, LocalDate today, List<RiskTaskFact> tasks, RiskShiftReportFact shiftReport) {
    public RiskContext(String revision, LocalDate today, List<RiskTaskFact> tasks) {
        this(revision, today, tasks, null);
    }
}
