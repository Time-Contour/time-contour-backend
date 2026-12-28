package com.timecontour.construction.internal.projects.web;

import com.timecontour.construction.internal.projects.application.ProjectMembershipApplicationService;
import com.timecontour.construction.internal.projects.dto.ProjectMemberCreateRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/projects/{projectId}/members")
public class ProjectMemberController {
    private final ProjectMembershipApplicationService membershipService;

    @PostMapping
    @PreAuthorize("@projectAccess.hasAnyRole(#p0, authentication, 'PROJECT_MANAGER')")
    public ResponseEntity<Void> addMember(@PathVariable UUID projectId,
                                          @AuthenticationPrincipal UUID actorId,
                                          @Valid @RequestBody ProjectMemberCreateRequest request) {
        membershipService.addMember(projectId, actorId, request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}