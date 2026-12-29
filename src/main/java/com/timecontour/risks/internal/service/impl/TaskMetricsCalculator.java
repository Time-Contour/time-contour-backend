package com.timecontour.risks.internal.service.impl;

import com.timecontour.ai.api.RiskContext;
import com.timecontour.ai.api.dto.RiskTaskFact;
import com.timecontour.ai.api.dto.RiskVolume;
import com.timecontour.projects.api.Team;
import com.timecontour.projects.api.dto.TeamDepartment;
import com.timecontour.tasks.api.dto.TaskSnapshot;
import java.math.*;
import java.math.BigDecimal;
import java.time.*;
import java.time.LocalDate;
import java.util.*;
import java.util.List;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

@Component
class TaskMetricsCalculator {
    private static final int DAYS_PER_WEEK = 7;
    private static final int WORKDAYS_PER_WEEK = 5;
    private static final int MAX_FORECAST_WORKDAYS = 36_500;
    private static final int MAX_FACT_TEXT_CHARACTERS = 350;
    private static final int VOLUME_SCALE = 3;
    /**
     * Формирует проверенный контекст ограниченного размера для AI-провайдера.
     */
    RiskContext context(Team team, List<TaskSnapshot> rows, LocalDate today) {
        return new RiskContext("group-v1", today, rows.stream().map(t -> fact(team, t, today)).toList());
    }

    /**
     * Преобразует снимок задачи в данные и показатели выполнения для AI-модели.
     */
    private RiskTaskFact fact(Team team, TaskSnapshot task, LocalDate today) {
        TeamDepartment department = team.department(task.department());
        LocalDate forecast = task.actualEnd() != null ? task.actualEnd() : task.expected();
        RiskVolume volume = null;
        if (department.construction()) {
            BigDecimal remaining = task.plan().subtract(task.done());
            TreeMap<LocalDate, BigDecimal> shifts = new TreeMap<>(task.output());
            BigDecimal sum = shifts.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal daily = divide(sum, shifts.size());
            LocalDate start = task.start().isAfter(today) ? task.start() : today;
            BigDecimal required = divide(remaining, days(start, task.end()));
            volume = new RiskVolume(task.plan(), task.done(), task.unit(), remaining, daily, required,
                shifts.isEmpty() ? null : shifts.lastKey(), List.copyOf(shifts.values()));
            if (remaining.signum() > 0 && daily != null && daily.signum() > 0) {
                BigDecimal count = remaining.divide(daily, 0, RoundingMode.CEILING);
                if (count.compareTo(BigDecimal.valueOf(MAX_FORECAST_WORKDAYS)) < 0) {
                    forecast = plus(start, count.intValue() - 1);
                }
            }
        }
        List<String> comments = task.comments().stream().map(c -> c.at() + " " + clean(c.text()) +
            (c.volume() == null ? "" : " Смена " + c.date() + ", объём " + c.volume() + ", рабочих " + c.workers() +
                ", простой " + c.downtime() + " " + clean(c.reason()))).toList();
        return new RiskTaskFact(task.id(), clean(task.code()), clean(task.title()), clean(task.description()), clean(department.name()), department.kind(),
            task.status(), task.start(), task.end(), task.expected(), forecast, task.progress(), clean(task.blocked()), clean(task.review()),
            task.related(), volume, comments);
    }

    /**
     * Вычисляет округлённое среднее значение; при отсутствии дней возвращает null.
     */
    private static BigDecimal divide(BigDecimal amount, long days) {
        return days <= 0 ? null : amount.divide(BigDecimal.valueOf(days), VOLUME_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * Подсчитывает рабочие дни включительно, исключая выходные.
     */
    static long days(LocalDate a, LocalDate b) {
        long length = Math.max(0, b.toEpochDay() - a.toEpochDay() + 1);
        long total = length / DAYS_PER_WEEK * WORKDAYS_PER_WEEK;
        for (int i = 0; i < length % DAYS_PER_WEEK; i++) {
            if (a.plusDays(i).getDayOfWeek().getValue() <= DayOfWeek.FRIDAY.getValue()) {
                total++;
            }
        }
        return total;
    }

    /**
     * Прибавляет к дате рабочие дни, пропуская выходные.
     */
    static LocalDate plus(LocalDate date, int days) {
        while (date.getDayOfWeek().getValue() > DayOfWeek.FRIDAY.getValue()) {
            date = date.plusDays(1);
        }
        date = date.plusWeeks(days / WORKDAYS_PER_WEEK);
        for (int i = 0; i < days % WORKDAYS_PER_WEEK; i++) {
            date = date.plusDays(1);
            if (date.getDayOfWeek() == DayOfWeek.SATURDAY) {
                date = date.plusDays(2);
            }
        }
        return date;
    }

    /**
     * Скрывает конфиденциальные данные и ограничивает объём текста для модели.
     */
    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String s = value.replaceAll("\\S+@\\S+|\\+?\\d[() \\d-]{8,}\\d|(?i)(?:bearer |sk-)\\S+", "[скрыто]");
        return s.substring(0, Math.min(MAX_FACT_TEXT_CHARACTERS, s.length()));
    }
}
