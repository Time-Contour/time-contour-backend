package com.timecontour.construction.internal.application;

import com.timecontour.construction.internal.projects.application.port.out.ProjectStore;
import com.timecontour.construction.internal.projects.domain.Project;
import com.timecontour.construction.internal.risks.domain.service.RiskCalculator;
import com.timecontour.construction.internal.tasks.application.port.out.DepartmentTaskStore;
import com.timecontour.construction.internal.works.application.port.out.WorkDependencyStore;
import com.timecontour.construction.internal.works.application.port.out.WorkItemStore;
import com.timecontour.construction.internal.works.application.port.out.WorkReportStore;
import com.timecontour.construction.internal.works.domain.WorkItem;
import com.timecontour.construction.internal.works.domain.WorkReport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ConstructionContextLoader {

    private final ProjectStore projectRepository;
    private final WorkItemStore workItemRepository;
    private final WorkReportStore workReportRepository;
    private final DepartmentTaskStore departmentTaskRepository;
    private final WorkDependencyStore workDependencyRepository;
    private final RiskCalculator riskCalculator;

    public ConstructionContextLoader(
            ProjectStore projectRepository,
            WorkItemStore workItemRepository,
            WorkReportStore workReportRepository,
            DepartmentTaskStore departmentTaskRepository,
            WorkDependencyStore workDependencyRepository,
            RiskCalculator riskCalculator
    ) {
        this.projectRepository = projectRepository;
        this.workItemRepository = workItemRepository;
        this.workReportRepository = workReportRepository;
        this.departmentTaskRepository = departmentTaskRepository;
        this.workDependencyRepository = workDependencyRepository;
        this.riskCalculator = riskCalculator;
    }

    public ConstructionContext load(UUID projectId) {
        Project project = requireProject(projectId);
        List<WorkItem> works = workItemRepository.findByProjectIdOrderByPlanStartDateAsc(projectId);
        List<UUID> workIds = works.stream().map(WorkItem::getId).toList();
        List<WorkReport> reports = workIds.isEmpty()
                ? List.of()
                : workReportRepository.findByWorkItemIdInOrderByReportDateAsc(workIds);
        var tasks = departmentTaskRepository.findByProjectIdOrderByDueDateAsc(projectId);
        var dependencies = workDependencyRepository.findByProjectId(projectId);
        var forecasts = riskCalculator.calculate(works, reports, tasks, dependencies);

        return new ConstructionContext(project, works, reports, tasks, dependencies, forecasts);
    }

    public Project requireProject(UUID projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> new ConstructionNotFoundException("Проект не найден."));
    }

    public WorkItem requireWork(UUID projectId, UUID workId) {
        return workItemRepository.findByIdAndProjectId(workId, projectId)
                .orElseThrow(() -> new ConstructionNotFoundException("Работа не найдена."));
    }
}
