package com.timecontour.construction.internal.projects.dto;

import com.timecontour.construction.internal.tasks.dto.DepartmentTaskView;
import com.timecontour.construction.internal.works.dto.WorkView;
import java.time.LocalDate;
import java.util.List;

public record OverviewView(
        ProjectView project,
        long totalWorks,
        long activeWorks,
        long worksAtRisk,
        long blockedDepartmentTasks,
        LocalDate forecastEndDate,
        long projectedDelayWorkingDays,
        List<WorkView> criticalWorks,
        List<DepartmentTaskView> urgentTasks,
        List<WeeklyProgress> progress
) {
}
