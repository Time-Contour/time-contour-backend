package com.timecontour.construction.internal.risks.web;

import com.timecontour.construction.internal.risks.application.port.in.RiskUseCases;
import com.timecontour.construction.internal.risks.dto.RiskAnalysisView;
import com.timecontour.construction.internal.risks.dto.RiskDecisionRequest;
import com.timecontour.construction.internal.risks.dto.RiskDecisionView;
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
@RequestMapping("/api/v1/projects/{projectId}/risks")
public class RiskController {
    private final RiskUseCases riskUseCases;

    @GetMapping
    @PreAuthorize("@projectAccess.canRead(#p0, authentication)")
    public ResponseEntity<List<WorkView>> risks(@PathVariable UUID projectId) {
        return ResponseEntity.ok(riskUseCases.listRisks(projectId));
    }

    @PostMapping("/{workId}/analysis")
    @PreAuthorize("@projectAccess.canRead(#p0, authentication)")
    public ResponseEntity<RiskAnalysisView> analyze(@PathVariable UUID projectId, @PathVariable UUID workId,
                                                     @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.ok(riskUseCases.analyzeRisk(projectId, workId, userId));
    }

    @PostMapping("/{workId}/decisions")
    @PreAuthorize("@projectAccess.hasAnyRole(#p0, authentication, 'PROJECT_MANAGER', 'FOREMAN')")
    public ResponseEntity<RiskDecisionView> decision(@PathVariable UUID projectId, @PathVariable UUID workId,
                                                     @AuthenticationPrincipal UUID userId,
                                                     @Valid @RequestBody RiskDecisionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(riskUseCases.createRiskDecision(projectId, workId, userId, request));
    }
}
