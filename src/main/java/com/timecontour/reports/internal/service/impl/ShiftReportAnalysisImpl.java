package com.timecontour.reports.internal.service.impl;

import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.reports.api.ShiftReportAnalysis;
import com.timecontour.reports.api.dto.*;
import com.timecontour.reports.internal.entity.ShiftReport;
import com.timecontour.reports.internal.entity.ShiftReportTask;
import com.timecontour.reports.internal.repository.ShiftReportRepository;
import com.timecontour.reports.internal.repository.ShiftReportTaskRepository;
import com.timecontour.tasks.api.TaskFacade;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class ShiftReportAnalysisImpl implements ShiftReportAnalysis {
    private static final int MAX_COMMENTS_PER_TASK = 10;
    private final ProjectAccess projectAccess;
    private final TaskFacade taskFacade;
    private final ShiftReportRepository shiftReportRepository;
    private final ShiftReportTaskRepository shiftReportTaskRepository;
    private final Clock clock;
    @Value("${app.risk.analysis.max-attempts}")
    private int maxAttempts;
    @Value("${app.risk.analysis.batch-size}")
    private int batchSize;
    @Value("${app.risk.analysis.lease-duration}")
    private Duration leaseDuration;
    @Value("${app.risk.analysis.retry-interval}")
    private Duration retryInterval;

    /** Возвращает очередь отчётов, независимую от очереди задач. */
    @Transactional(readOnly = true)
    public List<UUID> candidates(UUID projectId) {
        return shiftReportRepository.candidates(projectId, clock.instant(), PageRequest.of(0, batchSize));
    }

    /** Резервирует отчёт под блокировкой проекта и фиксирует входные данные. */
    public ShiftReportClaim claim(UUID projectId, UUID reportId) {
        projectAccess.lock(projectId);
        ShiftReport report = shiftReportRepository.findByProjectIdAndId(projectId, reportId).orElse(null);
        Instant now = clock.instant();
        if (report == null || !report.eligible(now, maxAttempts, retryInterval)) {
            return null;
        }
        UUID claimToken = UUID.randomUUID();
        report.claim(claimToken, now, leaseDuration);
        return new ShiftReportClaim(projectId, claimToken, snapshot(report));
    }

    /** Проверяет резервирование и актуальность отчёта и каждой связанной задачи. */
    public boolean complete(ShiftReportClaim claim, String inputHash) {
        projectAccess.lock(claim.projectId());
        ShiftReport report = shiftReportRepository.findByProjectIdAndId(claim.projectId(), claim.snapshot().id()).orElse(null);
        Instant now = clock.instant();
        if (report == null || !claim.token().equals(report.getAiClaimToken())) {
            return false;
        }
        if (!report.owned(claim.token(), now)) {
            report.fail(now, maxAttempts, retryInterval);
            return false;
        }
        if (!claim.snapshot().equals(snapshot(report))) {
            report.stale();
            return false;
        }
        report.finish(now, inputHash);
        return true;
    }

    /** Записывает ошибку только для ещё принадлежащего этому запуску отчёта. */
    public void failed(ShiftReportClaim claim) {
        projectAccess.lock(claim.projectId());
        shiftReportRepository.findByProjectIdAndId(claim.projectId(), claim.snapshot().id())
            .filter(report -> claim.token().equals(report.getAiClaimToken()))
            .ifPresent(report -> report.fail(clock.instant(), maxAttempts, retryInterval));
    }

    private ShiftReportSnapshot snapshot(ShiftReport report) {
        List<UUID> taskIds = shiftReportTaskRepository.findByShiftReportIdOrderByTaskId(report.getId()).stream()
            .map(ShiftReportTask::getTaskId).toList();
        return new ShiftReportSnapshot(report.getId(), report.getAuthorMemberId(), report.getReportDate(),
            report.getDescription(), report.getUpdatedAt(), taskFacade.snapshots(report.getProjectId(), taskIds, MAX_COMMENTS_PER_TASK));
    }
}
