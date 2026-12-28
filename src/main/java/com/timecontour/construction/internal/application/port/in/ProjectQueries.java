package com.timecontour.construction.internal.application.port.in;

import com.timecontour.construction.internal.dto.DepartmentView;
import com.timecontour.construction.internal.dto.OverviewView;
import com.timecontour.construction.internal.dto.ProjectView;
import com.timecontour.construction.internal.dto.ReportsView;

import java.util.List;
import java.util.UUID;

public interface ProjectQueries {

    List<ProjectView> listProjects(UUID userId);

    OverviewView getOverview(UUID projectId);

    List<DepartmentView> listDepartments(UUID projectId);

    ReportsView getReports(UUID projectId);
}
