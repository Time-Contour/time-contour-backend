package com.timecontour.risks.internal.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.timecontour.risks.internal.dto.RiskFeed;
import com.timecontour.risks.internal.dto.RiskOverview;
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

@Tag(name = "AI-риски")
@RestController
@RequestMapping("/api/v1/projects/{id}")
@RequiredArgsConstructor
public class RiskController {
    private final RiskService riskService;

    /**
     * Возвращает страницу актуальных рисков доступного пользователю проекта с фильтрами по статусу и критичности.
     */
    @Operation(summary = "Возвращает страницу актуальных рисков доступного пользователю проекта с фильтрами по статусу и критичности")
    @GetMapping("/risks")
    public RiskFeed list(@Parameter(hidden = true) @AuthenticationPrincipal UUID user,
                         @PathVariable UUID id,
                         @RequestParam(required = false) Status status,
                         @RequestParam(required = false) Severity severity,
                         @RequestParam(required = false) Integer page) {
        return riskService.list(user, id, status, severity, page);
    }

    /** Возвращает агрегаты актуальных рисков и AI-анализа. */
    @Operation(summary = "Сводка AI-рисков проекта")
    @GetMapping("/risks/summary")
    public RiskOverview summary(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
                                @PathVariable UUID id) {
        return riskService.summary(userId, id);
    }

    /**
     * Возвращает историю рисков выбранной задачи.
     */
    @Operation(summary = "Версии рисков, связанных с задачей",
        description = "Учитываются причины и затронутые задачи. current=true — актуальные версии, false — архив. "
            + "Без фильтра возвращается вся история по убыванию createdAt.")
    @GetMapping("/tasks/{task}/risks")
    public RiskFeed history(@Parameter(hidden = true) @AuthenticationPrincipal UUID user,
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
    @Operation(summary = "Возвращает краткую информацию о последнем актуальном риске задачи")
    @GetMapping("/tasks/{task}/risks/preview")
    public List<RiskPreview> preview(@Parameter(hidden = true) @AuthenticationPrincipal UUID user, @PathVariable UUID id, @PathVariable UUID task) {
        return riskService.preview(user, id, task);
    }

    /**
     * Изменяет статус актуального риска после проверки права управления рисками проекта.
     */
    @Operation(summary = "Изменяет статус актуального риска после проверки права управления рисками проекта")
    @PatchMapping("/risks/{risk}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void change(@Parameter(hidden = true) @AuthenticationPrincipal UUID user,
                       @PathVariable UUID id,
                       @PathVariable UUID risk,
                       @Valid @RequestBody RiskStatusRequest input) {
        riskService.change(user, id, risk, input);
    }
}
