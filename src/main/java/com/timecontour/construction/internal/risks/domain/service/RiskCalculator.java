package com.timecontour.construction.internal.risks.domain.service;

import com.timecontour.construction.internal.risks.domain.RiskLevel;
import com.timecontour.construction.internal.tasks.domain.DepartmentTask;
import com.timecontour.construction.internal.tasks.domain.DepartmentTaskStatus;
import com.timecontour.construction.internal.works.domain.Forecast;
import com.timecontour.construction.internal.works.domain.WorkDependency;
import com.timecontour.construction.internal.works.domain.WorkItem;
import com.timecontour.construction.internal.works.domain.WorkReport;
import com.timecontour.construction.internal.works.domain.WorkStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public class RiskCalculator {

    private final Clock clock;

    public RiskCalculator(Clock clock) {
        this.clock = clock;
    }

    public Map<UUID, Forecast> calculate(
            List<WorkItem> works,
            List<WorkReport> reports,
            List<DepartmentTask> tasks,
            List<WorkDependency> dependencies
    ) {
        Map<UUID, WorkItem> workById = works.stream()
                .collect(Collectors.toMap(WorkItem::getId, work -> work));
        Map<UUID, List<WorkReport>> reportsByWork = reports.stream()
                .collect(Collectors.groupingBy(report -> report.getWorkItem().getId()));
        Map<UUID, List<DepartmentTask>> tasksByWork = new HashMap<>();
        for (DepartmentTask task : tasks) {
            for (WorkItem work : task.getWorkItems()) {
                tasksByWork.computeIfAbsent(work.getId(), ignored -> new ArrayList<>()).add(task);
            }
        }
        Map<UUID, List<WorkDependency>> predecessorsByWork = dependencies.stream()
                .collect(Collectors.groupingBy(dependency -> dependency.getSuccessor().getId()));

        Map<UUID, Forecast> result = new HashMap<>();
        Set<UUID> visiting = new HashSet<>();
        for (WorkItem work : works) {
            forecast(work.getId(), workById, reportsByWork, tasksByWork, predecessorsByWork, result, visiting);
        }
        return Map.copyOf(result);
    }

    private Forecast forecast(
            UUID workId,
            Map<UUID, WorkItem> workById,
            Map<UUID, List<WorkReport>> reportsByWork,
            Map<UUID, List<DepartmentTask>> tasksByWork,
            Map<UUID, List<WorkDependency>> predecessorsByWork,
            Map<UUID, Forecast> cache,
            Set<UUID> visiting
    ) {
        Forecast cached = cache.get(workId);
        if (cached != null) {
            return cached;
        }
        if (!visiting.add(workId)) {
            throw new IllegalStateException("В графе работ обнаружен цикл зависимостей.");
        }

        WorkItem work = workById.get(workId);
        if (work == null) {
            throw new IllegalStateException("Работа из зависимости не найдена.");
        }

        LocalDate today = LocalDate.now(clock);
        LocalDate predictedStart = work.getPlanStartDate().isAfter(today) ? work.getPlanStartDate() : today;
        List<String> blockers = new ArrayList<>();
        List<String> reasons = new ArrayList<>();

        for (WorkDependency dependency : predecessorsByWork.getOrDefault(workId, List.of())) {
            Forecast predecessor = forecast(
                    dependency.getPredecessor().getId(),
                    workById,
                    reportsByWork,
                    tasksByWork,
                    predecessorsByWork,
                    cache,
                    visiting
            );
            if (predecessor.forecastEndDate() != null) {
                long effectiveLag = Math.max(0, dependency.getLagDays() + 1L - dependency.getReserveDays());
                LocalDate dependencyStart = addWorkingDays(predecessor.forecastEndDate(), effectiveLag);
                if (dependencyStart.isAfter(predictedStart)) {
                    predictedStart = dependencyStart;
                }
            }
            if (dependency.getPredecessor().getStatus() != WorkStatus.ACCEPTED) {
                blockers.add("Ожидает работу " + dependency.getPredecessor().getCode());
            }
        }

        for (DepartmentTask task : tasksByWork.getOrDefault(workId, List.of())) {
            if (task.getStatus() != DepartmentTaskStatus.COMPLETED) {
                LocalDate readyDate = task.getExpectedReadyDate() == null
                        ? task.getDueDate()
                        : task.getExpectedReadyDate();
                if (readyDate.isAfter(predictedStart)) {
                    predictedStart = readyDate;
                }
                blockers.add("Не готово обеспечение: " + task.getTitle());
            }
        }

        List<WorkReport> workReports = reportsByWork.getOrDefault(workId, List.of());
        BigDecimal remaining = work.getPlannedVolume().subtract(work.getCompletedVolume()).max(BigDecimal.ZERO);
        BigDecimal averageDailyOutput = averageDailyOutput(workReports, today);
        long plannedDuration = Math.max(1, countWorkingDays(work.getPlanStartDate(), work.getPlanEndDate()));
        long daysAvailable = Math.max(0, countWorkingDays(today, work.getPlanEndDate()));
        BigDecimal requiredDailyOutput = daysAvailable == 0
                ? remaining
                : remaining.divide(BigDecimal.valueOf(daysAvailable), 3, RoundingMode.HALF_UP);

        boolean insufficientData = false;
        LocalDate forecastEndDate;
        if (work.getStatus() == WorkStatus.ACCEPTED || remaining.signum() == 0) {
            forecastEndDate = workReports.stream()
                    .map(WorkReport::getReportDate)
                    .max(Comparator.naturalOrder())
                    .orElse(today);
        } else if (work.getStatus() == WorkStatus.PLANNED || work.getStatus() == WorkStatus.READY) {
            forecastEndDate = addWorkingDays(predictedStart, plannedDuration - 1);
        } else if (averageDailyOutput.signum() > 0) {
            long requiredDays = remaining.divide(averageDailyOutput, 0, RoundingMode.CEILING).longValue();
            forecastEndDate = addWorkingDays(predictedStart, Math.max(0, requiredDays - 1));
        } else {
            insufficientData = true;
            forecastEndDate = work.getPlanEndDate();
            reasons.add("Недостаточно отчётов о фактическом темпе выполнения.");
        }

        if (averageDailyOutput.signum() > 0 && requiredDailyOutput.signum() > 0
                && averageDailyOutput.compareTo(requiredDailyOutput) < 0) {
            reasons.add("Фактический темп ниже темпа, необходимого для завершения в срок.");
        }
        reasons.addAll(blockers);

        long delayWorkingDays = forecastEndDate.isAfter(work.getPlanEndDate())
                ? countWorkingDays(work.getPlanEndDate().plusDays(1), forecastEndDate)
                : 0;
        if (delayWorkingDays > 0) {
            reasons.add("Прогнозируемое отклонение от плана — " + delayWorkingDays + " раб. дн.");
        }

        RiskLevel riskLevel = insufficientData ? RiskLevel.INSUFFICIENT_DATA
                : delayWorkingDays >= 5 ? RiskLevel.CRITICAL
                : delayWorkingDays >= 3 ? RiskLevel.HIGH
                : delayWorkingDays >= 1 ? RiskLevel.MEDIUM
                : RiskLevel.LOW;

        Forecast forecast = new Forecast(
                forecastEndDate,
                delayWorkingDays,
                averageDailyOutput,
                requiredDailyOutput,
                riskLevel,
                blockers.isEmpty() ? "Готова к выполнению" : "Есть блокировки",
                List.copyOf(blockers),
                List.copyOf(reasons),
                insufficientData
        );
        visiting.remove(workId);
        cache.put(workId, forecast);
        return forecast;
    }

    private static BigDecimal averageDailyOutput(List<WorkReport> reports, LocalDate today) {
        LocalDate from = today.minusDays(14);
        List<WorkReport> recent = reports.stream()
                .filter(report -> !report.getReportDate().isBefore(from))
                .toList();
        if (recent.isEmpty()) {
            return BigDecimal.ZERO;
        }
        BigDecimal total = recent.stream()
                .map(WorkReport::getCompletedVolume)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long reportDays = recent.stream()
                .map(WorkReport::getReportDate)
                .distinct()
                .count();
        return reportDays == 0
                ? BigDecimal.ZERO
                : total.divide(BigDecimal.valueOf(reportDays), 3, RoundingMode.HALF_UP);
    }

    public static long countWorkingDays(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            return 0;
        }
        long count = 0;
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            if (day.getDayOfWeek().getValue() <= 5) {
                count++;
            }
        }
        return count;
    }

    public static LocalDate addWorkingDays(LocalDate start, long days) {
        LocalDate result = start;
        long remaining = Math.max(0, days);
        while (remaining > 0) {
            result = result.plusDays(1);
            if (result.getDayOfWeek().getValue() <= 5) {
                remaining--;
            }
        }
        while (result.getDayOfWeek().getValue() > 5) {
            result = result.plusDays(1);
        }
        return result;
    }
}
