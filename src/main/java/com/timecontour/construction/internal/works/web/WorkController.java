package com.timecontour.construction.internal.works.web;

import com.timecontour.construction.internal.works.application.port.in.WorkUseCases;
import com.timecontour.construction.internal.works.dto.ReportView;
import com.timecontour.construction.internal.works.dto.ReturnWorkRequest;
import com.timecontour.construction.internal.works.dto.WorkCreateRequest;
import com.timecontour.construction.internal.works.dto.WorkDetailView;
import com.timecontour.construction.internal.works.dto.WorkReportRequest;
import com.timecontour.construction.internal.works.dto.WorkView;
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
@RequestMapping("/api/v1/projects/{projectId}/works")
public class WorkController {
    private final WorkUseCases workUseCases;

    @GetMapping
    @PreAuthorize("@projectAccess.canRead(#p0, authentication)")
    public ResponseEntity<List<WorkView>> works(@PathVariable UUID projectId) {
        return ResponseEntity.ok(workUseCases.listWorks(projectId));
    }

    @PostMapping
    @PreAuthorize("@projectAccess.hasAnyRole(#p0, authentication, 'PROJECT_MANAGER', 'FOREMAN')")
    public ResponseEntity<WorkView> create(@PathVariable UUID projectId,
                                           @AuthenticationPrincipal UUID userId,
                                           @Valid @RequestBody WorkCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(workUseCases.createWork(projectId, userId, request));
    }

    @GetMapping("/{workId}")
    @PreAuthorize("@projectAccess.canRead(#p0, authentication)")
    public ResponseEntity<WorkDetailView> work(@PathVariable UUID projectId, @PathVariable UUID workId) {
        return ResponseEntity.ok(workUseCases.getWork(projectId, workId));
    }

    @PostMapping("/{workId}/reports")
    @PreAuthorize("@projectAccess.hasAnyRole(#p0, authentication, 'PROJECT_MANAGER', 'FOREMAN', 'BRIGADIER')")
    public ResponseEntity<ReportView> report(@PathVariable UUID projectId, @PathVariable UUID workId,
                                             @AuthenticationPrincipal UUID userId,
                                             @Valid @RequestBody WorkReportRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(workUseCases.addReport(projectId, workId, userId, request));
    }

    @PostMapping("/{workId}/submit-review")
    @PreAuthorize("@projectAccess.hasAnyRole(#p0, authentication, 'PROJECT_MANAGER', 'FOREMAN', 'BRIGADIER')")
    public ResponseEntity<Void> submitForReview(@PathVariable UUID projectId, @PathVariable UUID workId,
                                                @AuthenticationPrincipal UUID userId) {
        workUseCases.submitForReview(projectId, workId, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{workId}/accept")
    @PreAuthorize("@projectAccess.hasAnyRole(#p0, authentication, 'PROJECT_MANAGER', 'FOREMAN')")
    public ResponseEntity<Void> accept(@PathVariable UUID projectId, @PathVariable UUID workId,
                                       @AuthenticationPrincipal UUID userId) {
        workUseCases.acceptWork(projectId, workId, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{workId}/return")
    @PreAuthorize("@projectAccess.hasAnyRole(#p0, authentication, 'PROJECT_MANAGER', 'FOREMAN')")
    public ResponseEntity<Void> returnForRevision(@PathVariable UUID projectId, @PathVariable UUID workId,
                                                  @AuthenticationPrincipal UUID userId,
                                                  @RequestBody(required = false) ReturnWorkRequest request) {
        workUseCases.returnWork(projectId, workId, userId, request == null ? null : request.comment());
        return ResponseEntity.noContent().build();
    }
}
