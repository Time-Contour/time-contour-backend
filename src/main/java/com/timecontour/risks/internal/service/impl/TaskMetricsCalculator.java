package com.timecontour.risks.internal.service.impl;

import com.timecontour.ai.api.RiskContext;
import com.timecontour.ai.api.dto.RiskTaskFact;
import com.timecontour.ai.api.dto.RiskShiftReportFact;
import com.timecontour.reports.api.dto.ShiftReportSnapshot;
import com.timecontour.projects.api.Team;
import com.timecontour.projects.api.dto.TeamDepartment;
import com.timecontour.tasks.api.dto.TaskSnapshot;
import java.time.*;
import java.time.LocalDate;
import java.util.*;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class TaskMetricsCalculator {
    private static final int MAX_FACT_TEXT_CHARACTERS = 350;
    /**
     * Формирует проверенный контекст ограниченного размера для AI-провайдера.
     */
    RiskContext context(Team team, List<TaskSnapshot> rows, LocalDate today) {
        return new RiskContext("group-v1", today, rows.stream().map(t -> fact(team, t, today)).toList());
    }

    /**
     * Преобразует снимок задачи в данные и показатели выполнения для AI-модели.
     */
    RiskContext reportContext(Team team, ShiftReportSnapshot report, LocalDate today) {
        RiskShiftReportFact reportFact = new RiskShiftReportFact(report.id(), report.reportDate(), redact(report.description()));
        return new RiskContext("shift-report-v1", today, report.tasks().stream()
            .map(task -> fact(team, task, today)).toList(), reportFact);
    }

    /** Преобразует задачу в факты для AI. */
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
        String s = redact(value);
        return s.substring(0, Math.min(MAX_FACT_TEXT_CHARACTERS, s.length()));
    }
    /** Маскирует контакты и токены перед отправкой внешнему провайдеру. */
    private static String redact(String value) {
            return value.replaceAll("\\S+@\\S+|\\+?\\d[() \\d-]{8,}\\d|(?i)(?:bearer |sk-)\\S+", "[скрыто]");
    }
}
