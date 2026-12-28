package com.timecontour.construction.internal.application;

import com.timecontour.construction.internal.projects.domain.Project;
import com.timecontour.construction.internal.tasks.domain.DepartmentTask;
import com.timecontour.construction.internal.works.domain.Forecast;
import com.timecontour.construction.internal.works.domain.WorkDependency;
import com.timecontour.construction.internal.works.domain.WorkItem;
import com.timecontour.construction.internal.works.domain.WorkReport;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ConstructionContext(
        Project project,
        List<WorkItem> works,
        List<WorkReport> reports,
        List<DepartmentTask> tasks,
        List<WorkDependency> dependencies,
        Map<UUID, Forecast> forecasts
) {

    public ConstructionContext {
        works = List.copyOf(works);
        reports = List.copyOf(reports);
        tasks = List.copyOf(tasks);
        dependencies = List.copyOf(dependencies);
        forecasts = Map.copyOf(forecasts);
    }
}
