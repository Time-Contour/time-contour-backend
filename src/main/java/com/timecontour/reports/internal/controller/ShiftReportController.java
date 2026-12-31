package com.timecontour.reports.internal.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.timecontour.reports.internal.dto.*;
import com.timecontour.reports.internal.service.ShiftReportService;
import com.timecontour.shared.PageResult;
import jakarta.validation.Valid;

import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Сменные отчёты")
@RestController
@RequestMapping("/api/v1/projects/{projectId}/reports")
@RequiredArgsConstructor
public class ShiftReportController {
    private final ShiftReportService shiftReportService;

    /**
     * Возвращает доступные отчёты с серверной пагинацией.
     */
    @Operation(summary = "Сменные отчёты по убыванию даты создания",
        description = "Руководитель видит все отчёты проекта, остальные участники — свои. Нумерация страниц с 0. "
            + "В ответе items — записи страницы, total — число всех доступных отчётов.")
    @GetMapping
    public PageResult<ShiftReportView> list(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
                                            @PathVariable UUID projectId, @RequestParam(required = false) Integer page) {
        return shiftReportService.list(userId, projectId, page);
    }

    /**
     * Возвращает карточку отчёта.
     */
    @Operation(summary = "Возвращает карточку отчёта")
    @GetMapping("/{reportId}")
    public ShiftReportDetail detail(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId, @PathVariable UUID projectId,
                                    @PathVariable UUID reportId) {
        return shiftReportService.detail(userId, projectId, reportId);
    }

    /**
     * Создаёт отчёт текущего участника.
     */
    @Operation(summary = "Создаёт отчёт текущего участника")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UUID create(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId, @PathVariable UUID projectId,
                       @Valid @RequestBody ShiftReportRequest request) {
        return shiftReportService.create(userId, projectId, request);
    }

    /**
     * Сохраняет новую версию отчёта.
     */
    @Operation(summary = "Сохраняет новую версию отчёта")
    @PutMapping("/{reportId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId, @PathVariable UUID projectId,
                       @PathVariable UUID reportId, @Valid @RequestBody ShiftReportRequest request) {
        shiftReportService.update(userId, projectId, reportId, request);
    }
}
