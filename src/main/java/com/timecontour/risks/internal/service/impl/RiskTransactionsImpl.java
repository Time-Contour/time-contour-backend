package com.timecontour.risks.internal.service.impl;

import com.timecontour.ai.api.RiskContext;
import com.timecontour.ai.api.dto.RiskAnalysisResult;
import com.timecontour.ai.api.dto.RiskFinding;
import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.projects.api.Role;
import com.timecontour.projects.api.Team;
import com.timecontour.projects.api.dto.TeamMember;
import com.timecontour.risks.api.RiskDetected;
import com.timecontour.reports.api.ShiftReportAnalysis;
import com.timecontour.reports.api.dto.ShiftReportClaim;
import com.timecontour.reports.api.dto.ShiftReportSnapshot;
import com.timecontour.risks.internal.dto.RiskJob;
import com.timecontour.risks.internal.entity.AiRisk;
import com.timecontour.risks.internal.repository.RiskRepository;
import com.timecontour.risks.internal.service.RiskTransactions;
import com.timecontour.tasks.api.TaskFacade;
import com.timecontour.tasks.api.dto.TaskClaim;
import com.timecontour.tasks.api.dto.TaskSnapshot;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
@Transactional
@RequiredArgsConstructor
public class RiskTransactionsImpl implements RiskTransactions {
    private final TaskFacade taskFacade;
    private final ShiftReportAnalysis shiftReportAnalysis;
    private final ProjectAccess projectAccess;
    private final TaskMetricsCalculator taskMetricsCalculator;
    private final RiskRepository riskRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;
    private final ObjectMapper objectMapper;

    /**
     * Вычисляет стабильный хеш SHA-256 входных данных анализа.
     */
    private String digest(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Собирает ссылки всех выбранных отчётов без повторения идентификаторов задач.
     */
    private List<UUID> reportTaskIds(List<ShiftReportSnapshot> reports) {
        return reports.stream().flatMap(report -> report.taskIds().stream()).distinct().toList();
    }

    /**
     * Формирует общий контекст с учётом часового пояса проекта.
     */
    private RiskContext context(Team team, TaskClaim taskClaim, List<TaskSnapshot> tasks,
                                List<ShiftReportSnapshot> reports) {
        LocalDate today = LocalDate.now(clock.withZone(ZoneId.of(team.timezone())));
        return taskMetricsCalculator.context(team, tasks, taskClaim.reservedTaskIds(), reports, today);
    }

    /**
     * Под блокировкой проекта резервирует обе очереди, собирает снимки задач без дубликатов и расходует одну единицу квоты.
     * При исчерпании квоты транзакция откатывает резервирования и попытки.
     *
     * @param projectId идентификатор проекта
     * @return подготовленный пакет анализа или {@code null}, если готовых элементов нет
     * @throws BudgetExhausted если суточная квота проекта исчерпана
     */
    public RiskJob prepare(UUID projectId) {
        projectAccess.lock(projectId);
        TaskClaim taskClaim = taskFacade.claim(projectId);
        ShiftReportClaim reportClaim = shiftReportAnalysis.claim(projectId);
        if (taskClaim.reservedTaskIds().isEmpty() && reportClaim.snapshots().isEmpty()) {
            return null;
        }
        List<UUID> linkedTaskIds = reportTaskIds(reportClaim.snapshots());
        List<TaskSnapshot> tasks = taskFacade.contextSnapshots(projectId, taskClaim.reservedTaskIds(), linkedTaskIds);
        Set<UUID> snapshotTaskIds = tasks.stream().map(TaskSnapshot::id).collect(Collectors.toSet());
        if (!snapshotTaskIds.containsAll(taskClaim.reservedTaskIds())
            || !snapshotTaskIds.containsAll(linkedTaskIds)) {
            throw new IllegalStateException("Нет обязательной задачи в контексте анализа");
        }
        RiskContext input = context(projectAccess.snapshot(projectId), taskClaim, tasks, reportClaim.snapshots());
        String hash = digest(objectMapper.writeValueAsString(input));
        if (!projectAccess.reserve(projectId, clock.instant())) {
            // Откат транзакции освобождает обе очереди без расходования попыток.
            throw new BudgetExhausted();
        }
        return new RiskJob(projectId, taskClaim, reportClaim, tasks, input, hash);
    }

    /**
     * Проверяет актуальность снимков и обоих резервирований под блокировкой проекта.
     * Сохраняет риски и завершает обе очереди атомарно либо освобождает устаревшие резервирования.
     *
     * @param job исходный пакет анализа
     * @param result проверенный результат AI
     */
    public void commit(RiskJob job, RiskAnalysisResult result) {
        UUID projectId = job.projectId();
        projectAccess.lock(projectId);
        List<ShiftReportSnapshot> reports = shiftReportAnalysis.currentSnapshots(job.reportClaim());
        List<TaskSnapshot> tasks = taskFacade.contextSnapshots(projectId, job.taskClaim().reservedTaskIds(),
            reportTaskIds(reports));
        Team team = projectAccess.snapshot(projectId);
        Instant now = clock.instant();
        if (!job.reportClaim().snapshots().equals(reports) || !job.taskSnapshots().equals(tasks)
            || !taskFacade.isCurrent(job.taskClaim(), now) || !shiftReportAnalysis.isCurrent(job.reportClaim(), now)
            || !job.hash().equals(digest(objectMapper.writeValueAsString(context(team, job.taskClaim(), tasks, reports))))) {
            taskFacade.discard(job.taskClaim());
            shiftReportAnalysis.discard(job.reportClaim());
            return;
        }
        taskFacade.complete(job.taskClaim(), now);
        shiftReportAnalysis.complete(job.reportClaim(), job.hash(), now);
        saveFindings(team, tasks, result);
    }

    /**
     * Фиксирует ошибку обеих очередей, не меняя контекстные задачи и новые версии.
     */
    public void failed(RiskJob job) {
        projectAccess.lock(job.projectId());
        taskFacade.failed(job.taskClaim());
        shiftReportAnalysis.failed(job.reportClaim());
    }

    /** Сортировка строк UUID совпадает с порядком UUID в PostgreSQL при переносе старых записей. */
    private String sortedIds(List<UUID> taskIds) {
        return taskIds.stream().map(UUID::toString).distinct().sorted().collect(Collectors.joining(","));
    }

    /**
     * Обновляет общую ленту рисков независимо от источника анализа.
     */
    private void saveFindings(Team team, List<TaskSnapshot> tasks, RiskAnalysisResult result) {
        if (result.risks().isEmpty()) {
            return;
        }
        UUID projectId = team.projectId();
        Map<String, RiskFinding> unique = new HashMap<>();
        for (RiskFinding finding : result.risks()) {
            String key = digest(sortedIds(finding.causeTaskIds()) + ":" + sortedIds(finding.affectedTaskIds()));
            unique.putIfAbsent(key, finding);
        }
        Map<String, AiRisk> previous = riskRepository.findByProjectIdAndCurrentTrueAndFingerprintIn(projectId, unique.keySet()).stream()
            .collect(Collectors.toMap(AiRisk::getFingerprint, risk -> risk));
        Instant now = clock.instant();
        previous.values().forEach(risk -> risk.retire(now));
        riskRepository.flush();
        unique.forEach((key, finding) -> {
            AiRisk old = previous.get(key);
            AiRisk savedRisk = riskRepository.save(new AiRisk(projectId, key, finding, old, now));
            if (old == null || savedRisk.getSeverity().compareTo(old.getSeverity()) > 0) {
                notify(team, savedRisk, tasks, now);
            }
        });
    }

    /**
     * Публикует уведомления для соответствующих участников проекта.
     */
    private void notify(Team team, AiRisk risk, List<TaskSnapshot> tasks, Instant now) {
        Set<UUID> recipients = new HashSet<>();
        for (TeamMember member : team.members().values()) {
            if (member.role() == Role.PROJECT_MANAGER) {
                recipients.add(member.userId());
            }
        }
        for (TaskSnapshot taskSnapshot : tasks) {
            if (!risk.getRelatedTasks().affectedTaskIds().contains(taskSnapshot.id())) {
                continue;
            }
            if (taskSnapshot.assigneeMemberId() != null) {
                recipients.add(team.member(taskSnapshot.assigneeMemberId()).userId());
            }
            team.members().values().stream().filter(member -> taskSnapshot.departmentId().equals(member.departmentId()))
                .filter(member -> member.role() == Role.FOREMAN || member.role() == Role.DEPARTMENT_HEAD)
                .forEach(member -> recipients.add(member.userId()));
        }
        for (UUID user : recipients) {
            eventPublisher.publishEvent(new RiskDetected(risk.getId(), team.projectId(), risk.getId(), user, now));
        }
    }
}
