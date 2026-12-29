package com.timecontour.risks.internal.controller;

import com.timecontour.risks.internal.service.RiskService;
import com.timecontour.risks.internal.dto.RiskView.*;
import com.timecontour.risks.internal.entity.AiRisk.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import java.util.*;

@RestController
@RequestMapping("/api/v1/projects/{id}")
@RequiredArgsConstructor
public class RiskController {
    private final RiskService service;

    @GetMapping("/risks")
    public Feed list(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @RequestParam(required=false) Status status,
            @RequestParam(required=false) Severity severity,
            @RequestParam(required=false) String category,
            @RequestParam(required=false) Integer page) {
        return service.list(user, id, status, severity, category, page);
    }

    @GetMapping("/tasks/{task}/risks")
    public Feed history(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @PathVariable UUID task,
            @RequestParam(required=false) Status status,
            @RequestParam(required=false) Severity severity,
            @RequestParam(required=false) Boolean current,
            @RequestParam(required=false) Integer page) {
        return service.history(user, id, task, status, severity, current, page);
    }

    @GetMapping("/tasks/{task}/risks/preview")
    public List<Preview> preview(@AuthenticationPrincipal UUID user, @PathVariable UUID id, @PathVariable UUID task) {
        return service.preview(user, id, task);
    }

    @PatchMapping("/risks/{risk}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void change(@AuthenticationPrincipal UUID user,
            @PathVariable UUID id,
            @PathVariable UUID risk,
            @Valid @RequestBody Change input) {
        service.change(user, id, risk, input);
    }
}
