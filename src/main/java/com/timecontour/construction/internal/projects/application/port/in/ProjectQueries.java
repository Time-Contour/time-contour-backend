package com.timecontour.construction.internal.projects.application.port.in;

import com.timecontour.construction.internal.projects.dto.DepartmentView;
import com.timecontour.construction.internal.projects.dto.OverviewView;
import com.timecontour.construction.internal.projects.dto.ProjectView;
import com.timecontour.construction.internal.projects.dto.ReportsView;

import java.util.List;
import java.util.UUID;

public interface ProjectQueries {

    List<ProjectView> listProjects(UUID userId);

    OverviewView getOverview(UUID projectId);

    List<DepartmentView> listDepartments(UUID projectId);

    ReportsView getReports(UUID projectId);
}
