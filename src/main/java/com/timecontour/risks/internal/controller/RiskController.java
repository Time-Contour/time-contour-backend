package com.timecontour.risks.internal.controller;

import com.timecontour.risks.internal.dto.RiskFeed;
import com.timecontour.risks.internal.dto.RiskPreview;
import com.timecontour.risks.internal.dto.RiskStatusRequest;
import com.timecontour.risks.internal.entity.AiRisk.*;
import com.timecontour.risks.internal.service.RiskService;
import jakarta.validation.Valid;

import java.util.List;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/projects/{id}")
@RequiredArgsConstructor
public class RiskController {
    private final RiskService riskService;

    /**
     * Возвращает страницу актуальных рисков доступного пользователю проекта с фильтрами статуса, критичности и категории.
     */
    @GetMapping("/risks")
    public RiskFeed list(@AuthenticationPrincipal UUID user,
                         @PathVariable UUID id,
                         @RequestParam(required = false) Status status,
                         @RequestParam(required = false) Severity severity,
                         @RequestParam(required = false) String category,
                         @RequestParam(required = false) Integer page) {
        return riskService.list(user, id, status, severity, category, page);
    }

    /**
     * Возвращает историю рисков выбранной задачи.
     */
    @GetMapping("/tasks/{task}/risks")
    public RiskFeed history(@AuthenticationPrincipal UUID user,
                            @PathVariable UUID id,
                            @PathVariable UUID task,
                            @RequestParam(required = false) Status status,
                            @RequestParam(required = false) Severity severity,
                            @RequestParam(required = false) Boolean current,
                            @RequestParam(required = false) Integer page) {
        return riskService.history(user, id, task, status, severity, current, page);
    }

    /**
     * Возвращает краткую информацию о последнем актуальном риске задачи.
     */
    @GetMapping("/tasks/{task}/risks/preview")
    public List<RiskPreview> preview(@AuthenticationPrincipal UUID user, @PathVariable UUID id, @PathVariable UUID task) {
        return riskService.preview(user, id, task);
    }

    /**
     * Изменяет статус актуального риска после проверки права управления рисками проекта.
     */
    @PatchMapping("/risks/{risk}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void change(@AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID risk,
                       @Valid @RequestBody RiskStatusRequest input) {
        riskService.change(user, id, risk, input);
    }
}
