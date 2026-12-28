package com.timecontour.construction.internal.projects.web;

import com.timecontour.construction.internal.projects.application.port.in.ProjectQueries;
import com.timecontour.construction.internal.projects.dto.DepartmentView;
import com.timecontour.construction.internal.projects.dto.OverviewView;
import com.timecontour.construction.internal.projects.dto.ProjectView;
import com.timecontour.construction.internal.projects.dto.ReportsView;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/projects")
public class ProjectController {
    private final ProjectQueries projectQueries;

    @GetMapping
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<List<ProjectView>> projects(@AuthenticationPrincipal UUID userId) {
        return ResponseEntity.ok(projectQueries.listProjects(userId));
    }

    @GetMapping("/{projectId}/overview")
    @PreAuthorize("@projectAccess.canRead(#p0, authentication)")
    public ResponseEntity<OverviewView> overview(@PathVariable UUID projectId) {
        return ResponseEntity.ok(projectQueries.getOverview(projectId));
    }

    @GetMapping("/{projectId}/departments")
    @PreAuthorize("@projectAccess.canRead(#p0, authentication)")
    public ResponseEntity<List<DepartmentView>> departments(@PathVariable UUID projectId) {
        return ResponseEntity.ok(projectQueries.listDepartments(projectId));
    }

    @GetMapping("/{projectId}/reports")
    @PreAuthorize("@projectAccess.canRead(#p0, authentication)")
    public ResponseEntity<ReportsView> reports(@PathVariable UUID projectId) {
        return ResponseEntity.ok(projectQueries.getReports(projectId));
    }
}
