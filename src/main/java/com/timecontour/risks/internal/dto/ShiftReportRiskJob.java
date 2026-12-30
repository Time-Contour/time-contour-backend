package com.timecontour.risks.internal.dto;

import com.timecontour.ai.api.RiskContext;
import com.timecontour.reports.api.dto.ShiftReportClaim;

public record ShiftReportRiskJob(ShiftReportClaim claim, RiskContext input, String hash) {}
