package com.timecontour.reports.internal.service.impl;

import com.timecontour.reports.internal.mapper.ShiftReportMapper;

import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.reports.api.ShiftReportAnalysis;
import com.timecontour.reports.api.dto.*;
import com.timecontour.reports.internal.entity.ShiftReport;
import com.timecontour.reports.internal.entity.ShiftReportTask;
import com.timecontour.reports.internal.repository.ShiftReportRepository;
import com.timecontour.reports.internal.repository.ShiftReportTaskRepository;

import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class ShiftReportAnalysisImpl implements ShiftReportAnalysis {
    private final ProjectAccess projectAccess;
    private final ShiftReportMapper shiftReportMapper;
    private final ShiftReportRepository shiftReportRepository;
    private final ShiftReportTaskRepository shiftReportTaskRepository;
    private final Clock clock;

    @Value("${app.risk.analysis.max-attempts}")
    private int maxAttempts;

    @Value("${app.risk.analysis.lease-duration}")
    private Duration leaseDuration;

    @Value("${app.risk.analysis.retry-interval}")
    private Duration retryInterval;

    /**
     * Резервирует готовые отчёты под блокировкой проекта, независимо от очереди задач.
     */
    public ShiftReportClaim claim(UUID projectId) {
        projectAccess.lock(projectId);
        Instant now = clock.instant();
        List<ShiftReport> reports = shiftReportRepository.candidates(projectId, now).stream()
            .filter(report -> report.claim(now, leaseDuration, maxAttempts)).toList();
        shiftReportRepository.flush();
        Map<UUID, Long> versions = reports.stream()
            .collect(Collectors.toUnmodifiableMap(ShiftReport::getId, ShiftReport::getLockVersion));
        return new ShiftReportClaim(projectId, versions, snapshots(reports));
    }

    /**
     * Загружает все отчёты исходного пакета, включая уже изменённые или перерезервированные.
     */
    private List<ShiftReport> claimedReports(ShiftReportClaim claim) {
        List<UUID> reportIds = claim.snapshots().stream().map(ShiftReportSnapshot::id).toList();
        if (reportIds.isEmpty()) {
            return List.of();
        }
        return shiftReportRepository.findAllByProjectIdAndIdIn(claim.projectId(), reportIds);
    }

    /**
     * Формирует снимки текущих отчётов одним пакетным запросом связей.
     */
    @Transactional(readOnly = true)
    public List<ShiftReportSnapshot> currentSnapshots(ShiftReportClaim claim) {
        return snapshots(claimedReports(claim));
    }

    /**
     * Возвращает только отчёты, которыми всё ещё владеет этот запуск.
     */
    private List<ShiftReport> owned(ShiftReportClaim claim) {
        return claimedReports(claim).stream()
            .filter(report -> report.ownedBy(claim.versions().get(report.getId()))).toList();
    }

    /**
     * Проверяет принадлежность и срок всех резервирований до фиксации общего результата.
     */
    public boolean isCurrent(ShiftReportClaim claim, Instant now) {
        projectAccess.lock(claim.projectId());
        List<ShiftReport> reports = owned(claim);
        return reports.size() == claim.snapshots().size()
            && reports.stream().allMatch(report -> report.busy(now));
    }

    /**
     * Завершает только отчёты текущего резервирования после проверки всего пакета.
     */
    public void complete(ShiftReportClaim claim, String inputHash, Instant now) {
        projectAccess.lock(claim.projectId());
        List<ShiftReport> reports = owned(claim);
        if (reports.size() != claim.snapshots().size()
            || reports.stream().anyMatch(report -> !report.busy(now))) {
            throw new IllegalStateException("Резервирование отчётов устарело");
        }
        reports.forEach(report -> report.finish(now, inputHash));
    }

    /**
     * Освобождает устаревшие резервирования, не затрагивая новые версии отчётов.
     */
    public void discard(ShiftReportClaim claim) {
        projectAccess.lock(claim.projectId());
        Instant now = clock.instant();
        for (ShiftReport report : owned(claim)) {
            if (report.busy(now)) {
                report.discardClaim();
            } else {
                report.fail(now, maxAttempts, retryInterval);
            }
        }
    }

    /**
     * Записывает ошибку только для ещё принадлежащих этому запуску отчётов.
     */
    public void failed(ShiftReportClaim claim) {
        projectAccess.lock(claim.projectId());
        Instant now = clock.instant();
        owned(claim).forEach(report -> report.fail(now, maxAttempts, retryInterval));
    }

    /**
     * Сохраняет стабильный порядок отчётов и идентификаторов связанных задач.
     */
    private List<ShiftReportSnapshot> snapshots(List<ShiftReport> reports) {
        if (reports.isEmpty()) {
            return List.of();
        }
        List<UUID> reportIds = reports.stream().map(ShiftReport::getId).toList();
        Map<UUID, List<UUID>> taskIdsByReport = shiftReportTaskRepository
            .findByShiftReportIdInOrderByShiftReportIdAscTaskIdAsc(reportIds).stream()
            .collect(Collectors.groupingBy(ShiftReportTask::getShiftReportId,
                Collectors.mapping(ShiftReportTask::getTaskId, Collectors.toList())));
        return reports.stream().sorted(Comparator.comparing(ShiftReport::getId))
            .map(report -> shiftReportMapper.toSnapshot(report, List.copyOf(taskIdsByReport.getOrDefault(report.getId(), List.of()))))
            .toList();
    }
}
