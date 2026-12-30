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
import com.timecontour.risks.internal.dto.ShiftReportRiskJob;
import com.timecontour.risks.internal.dto.RiskJob;
import com.timecontour.risks.internal.entity.AiRisk;
import com.timecontour.risks.internal.repository.RiskRepository;
import com.timecontour.risks.internal.service.RiskTransactions;
import com.timecontour.tasks.api.TaskFacade;
import com.timecontour.tasks.api.dto.TaskClaim;
import com.timecontour.tasks.api.dto.TaskSnapshot;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import java.util.Map;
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
     * Формирует проверенный контекст ограниченного размера для AI-провайдера.
     */
    private RiskContext context(Team team, TaskClaim claim) {
        return taskMetricsCalculator.context(team, claim.snapshots(), LocalDate.now(clock.withZone(ZoneId.of(team.timezone()))));
    }

    /**
     * Резервирует лимит анализа проекта и формирует согласованный снимок входных данных.
     */
    public RiskJob prepare(UUID projectId, UUID taskId) {
        TaskClaim claim = taskFacade.claim(projectId, taskId);
        if (claim == null) {
            return null;
        }
        RiskContext input = context(projectAccess.snapshot(projectId), claim);
        String hash = digest(objectMapper.writeValueAsString(input));
        if (!projectAccess.reserve(projectId, clock.instant())) {
            // Отменяем также резервирование анализа. Проект будет проверен при следующем запуске планировщика.
            throw new BudgetExhausted();
        }
        return new RiskJob(claim, input, hash);
    }

    /**
     * Сохраняет проверенные результаты анализа, только если исходные данные задач ещё актуальны.
     */
    public void commit(RiskJob job, RiskAnalysisResult result) {
        TaskClaim claim = job.claim();
        UUID projectId = claim.projectId();
        projectAccess.lock(projectId);
        Team team = projectAccess.snapshot(projectId);
        if (!job.hash().equals(digest(objectMapper.writeValueAsString(context(team, claim))))) {
            taskFacade.discard(claim);
            return;
        }
        if (!taskFacade.complete(claim, job.hash())) {
            return;
        }
        saveFindings(team, claim.claimToken(), claim.snapshots(), result);
    }

    /** Резервирует отчёт, не изменяя состояние связанных задач. */
    public ShiftReportRiskJob prepareReport(UUID projectId, UUID reportId) {
        ShiftReportClaim claim = shiftReportAnalysis.claim(projectId, reportId);
        if (claim == null) {
            return null;
        }
        Team team = projectAccess.snapshot(projectId);
        RiskContext input = taskMetricsCalculator.reportContext(team, claim.snapshot(),
            LocalDate.now(clock.withZone(ZoneId.of(team.timezone()))));
        if (!projectAccess.reserve(projectId, clock.instant())) {
            throw new BudgetExhausted();
        }
        return new ShiftReportRiskJob(claim, input, digest(objectMapper.writeValueAsString(input)));
    }

    /** Фиксирует результат отчёта и риски в одной транзакции. */
    public void commitReport(ShiftReportRiskJob job, RiskAnalysisResult result) {
        ShiftReportClaim claim = job.claim();
        if (shiftReportAnalysis.complete(claim, job.hash())) {
            saveFindings(projectAccess.snapshot(claim.projectId()), claim.token(), claim.snapshot().tasks(), result);
        }
    }

    /** Обновляет общую ленту рисков независимо от источника анализа. */
    private void saveFindings(Team team, UUID claimToken, List<TaskSnapshot> tasks, RiskAnalysisResult result) {
        if (result.risks().isEmpty()) {
            return;
        }
        UUID projectId = team.projectId();
        Map<String, RiskFinding> unique = new HashMap<>();
        for (RiskFinding finding : result.risks()) {
            String key = digest(finding.category() + new TreeSet<>(finding.causeTaskIds()) + ":" + new TreeSet<>(finding.affectedTaskIds()));
            unique.putIfAbsent(key, finding);
        }
        Map<String, AiRisk> previous = riskRepository.findByProjectIdAndCurrentTrueAndFingerprintIn(projectId, unique.keySet()).stream()
            .collect(Collectors.toMap(AiRisk::getFingerprint, r -> r));
        Instant now = clock.instant();
        previous.values().forEach(r -> r.retire(now));
        riskRepository.flush();
        unique.forEach((key, finding) -> {
            AiRisk old = previous.get(key);
            AiRisk savedRisk = riskRepository.save(new AiRisk(projectId, claimToken, key, finding, old, now));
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
