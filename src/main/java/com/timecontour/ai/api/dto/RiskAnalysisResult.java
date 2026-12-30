package com.timecontour.ai.api.dto;

import java.util.List;

public record RiskAnalysisResult(List<RiskFinding> risks) {
}
