package com.timecontour.construction.internal.dto;

import java.util.List;

public record WorkDetailView(
        WorkView work,
        List<ReportView> reports,
        List<String> predecessorWorks,
        List<String> successorWorks,
        List<DepartmentTaskView> linkedTasks
) {
}
