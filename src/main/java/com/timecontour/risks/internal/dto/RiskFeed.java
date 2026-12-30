package com.timecontour.risks.internal.dto;

import com.timecontour.tasks.api.dto.TaskAnalysisSummary;
import com.timecontour.tasks.api.dto.TaskLink;

import java.util.List;

public record RiskFeed(List<RiskView> items, long total, List<TaskLink> links, TaskAnalysisSummary analysis,
                       boolean manage, String provider) {
}
