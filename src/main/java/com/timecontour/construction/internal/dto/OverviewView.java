package com.timecontour.construction.internal.dto;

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
