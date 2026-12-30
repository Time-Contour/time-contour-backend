package com.timecontour.risks.internal.service.impl;

import com.timecontour.ai.api.RiskContext;
import com.timecontour.ai.api.dto.RiskTaskFact;
import com.timecontour.ai.api.dto.RiskShiftReportFact;
import com.timecontour.reports.api.dto.ShiftReportSnapshot;
import com.timecontour.projects.api.Team;
import com.timecontour.projects.api.dto.TeamDepartment;
import com.timecontour.tasks.api.dto.TaskSnapshot;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Component;

@Component
class TaskMetricsCalculator {
    private static final int MAX_FACT_TEXT_CHARACTERS = 350;

    /**
     * Преобразует снимки проекта в общий JSON-контекст AI, сохраняя связи отчётов с задачами и ограничивая длину отдельных текстовых полей.
     *
     * @param team снимок проекта с отделами и часовым поясом
     * @param tasks снимки всех задач контекста
     * @param reservedTaskIds идентификаторы задач, выбранных для анализа
     * @param reports снимки выбранных сменных отчётов
     * @param today текущая дата проекта
     * @return входные данные общего анализа рисков
     */
    RiskContext context(Team team, List<TaskSnapshot> tasks, List<UUID> reservedTaskIds,
                        List<ShiftReportSnapshot> reports, LocalDate today) {
        List<RiskTaskFact> taskFacts = tasks.stream().map(task -> fact(team, task, today)).toList();
        List<RiskShiftReportFact> reportFacts = reports.stream()
            .map(report -> new RiskShiftReportFact(report.id(), report.reportDate(), redact(report.description()), report.taskIds()))
            .toList();
        return new RiskContext("project-batch-v1", today, taskFacts, List.copyOf(reservedTaskIds), reportFacts);
    }

    /**
     * Преобразует задачу в факты для AI.
     */
    private RiskTaskFact fact(Team team, TaskSnapshot task, LocalDate today) {
        TeamDepartment department = team.department(task.departmentId());
        boolean overdue = task.plannedEnd().isBefore(today) && !Set.of("COMPLETED", "ACCEPTED").contains(task.status());
        List<String> comments = task.comments().stream()
            .map(comment -> comment.at() + " " + clean(comment.text())).toList();
        return new RiskTaskFact(task.id(), clean(task.code()), clean(task.title()), clean(task.description()),
            clean(department.name()), task.status(), task.plannedStart(), task.plannedEnd(), clean(task.location()),
            overdue, task.relatedTaskIds(), comments);
    }

    /**
     * Скрывает конфиденциальные данные и ограничивает объём текста для модели.
     */
    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String redacted = redact(value);
        return redacted.substring(0, Math.min(MAX_FACT_TEXT_CHARACTERS, redacted.length()));
    }

    /**
     * Маскирует контакты и токены перед отправкой внешнему провайдеру.
     */
    private static String redact(String value) {
        return value.replaceAll("\\S+@\\S+|\\+?\\d[() \\d-]{8,}\\d|(?i)(?:bearer |sk-)\\S+", "[скрыто]");
    }
}
