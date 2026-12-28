package com.timecontour.construction.internal.works.dto;

import com.timecontour.construction.internal.tasks.dto.DepartmentTaskView;
import java.util.List;

public record WorkDetailView(
        WorkView work,
        List<ReportView> reports,
        List<String> predecessorWorks,
        List<String> successorWorks,
        List<DepartmentTaskView> linkedTasks
) {
}
