package com.timecontour.construction.internal.tasks.web;

import com.timecontour.construction.internal.tasks.application.port.in.DepartmentTaskUseCases;
import com.timecontour.construction.internal.tasks.dto.DepartmentTaskCreateRequest;
import com.timecontour.construction.internal.tasks.dto.DepartmentTaskUpdateRequest;
import com.timecontour.construction.internal.tasks.dto.DepartmentTaskView;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/projects/{projectId}/department-tasks")
public class DepartmentTaskController {
    private final DepartmentTaskUseCases departmentTaskUseCases;

    @GetMapping
    @PreAuthorize("@projectAccess.canRead(#p0, authentication)")
    public ResponseEntity<List<DepartmentTaskView>> tasks(@PathVariable UUID projectId) {
        return ResponseEntity.ok(departmentTaskUseCases.listDepartmentTasks(projectId));
    }

    @PostMapping
    @PreAuthorize("@projectAccess.hasAnyRole(#p0, authentication, 'PROJECT_MANAGER', 'FOREMAN', 'DEPARTMENT_HEAD')")
    public ResponseEntity<DepartmentTaskView> create(@PathVariable UUID projectId,
                                                     @AuthenticationPrincipal UUID userId,
                                                     @Valid @RequestBody DepartmentTaskCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(departmentTaskUseCases.createDepartmentTask(projectId, userId, request));
    }

    @PatchMapping("/{taskId}")
    @PreAuthorize("@projectAccess.hasAnyRole(#p0, authentication, 'PROJECT_MANAGER', 'FOREMAN', 'DEPARTMENT_HEAD', 'DEPARTMENT_MEMBER')")
    public ResponseEntity<DepartmentTaskView> update(@PathVariable UUID projectId, @PathVariable UUID taskId,
                                                     @AuthenticationPrincipal UUID userId,
                                                     @Valid @RequestBody DepartmentTaskUpdateRequest request) {
        return ResponseEntity.ok(departmentTaskUseCases.updateDepartmentTask(projectId, taskId, userId, request));
    }
}
