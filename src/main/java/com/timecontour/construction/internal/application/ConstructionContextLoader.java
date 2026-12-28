package com.timecontour.construction.internal.application;

import com.timecontour.construction.internal.domain.Project;
import com.timecontour.construction.internal.domain.WorkItem;
import com.timecontour.construction.internal.domain.WorkReport;
import com.timecontour.construction.internal.persistence.DepartmentTaskRepository;
import com.timecontour.construction.internal.persistence.ProjectRepository;
import com.timecontour.construction.internal.persistence.WorkDependencyRepository;
import com.timecontour.construction.internal.persistence.WorkItemRepository;
import com.timecontour.construction.internal.persistence.WorkReportRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ConstructionContextLoader {

    private final ProjectRepository projectRepository;
    private final WorkItemRepository workItemRepository;
    private final WorkReportRepository workReportRepository;
    private final DepartmentTaskRepository departmentTaskRepository;
    private final WorkDependencyRepository workDependencyRepository;
    private final RiskCalculator riskCalculator;

    public ConstructionContextLoader(
            ProjectRepository projectRepository,
            WorkItemRepository workItemRepository,
            WorkReportRepository workReportRepository,
            DepartmentTaskRepository departmentTaskRepository,
            WorkDependencyRepository workDependencyRepository,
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
