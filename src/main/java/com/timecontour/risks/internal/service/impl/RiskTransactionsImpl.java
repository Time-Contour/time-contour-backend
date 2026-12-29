package com.timecontour.risks.internal.service.impl;

import com.timecontour.ai.api.RiskContext;
import com.timecontour.ai.api.dto.RiskAnalysisResult;
import com.timecontour.ai.api.dto.RiskFinding;
import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.projects.api.Role;
import com.timecontour.projects.api.Team;
import com.timecontour.projects.api.dto.TeamMember;
import com.timecontour.risks.api.RiskDetected;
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
        return taskMetricsCalculator.context(team, claim.group(), LocalDate.now(clock.withZone(ZoneId.of(team.timezone()))));
    }

    /**
     * Резервирует лимит анализа проекта и формирует согласованный снимок входных данных.
     */
    public RiskJob prepare(UUID project, UUID task) {
        TaskClaim claim = taskFacade.claim(project, task);
        if (claim == null) {
            return null;
        }
        RiskContext input = context(projectAccess.snapshot(project), claim);
        String hash = digest(objectMapper.writeValueAsString(input));
        if (!taskFacade.needsAnalysis(claim, hash)) {
            return null;
        }
        if (!projectAccess.reserve(project, clock.instant())) {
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
        UUID project = claim.project();
        projectAccess.lock(project);
        Team team = projectAccess.snapshot(project);
        if (!job.hash().equals(digest(objectMapper.writeValueAsString(context(team, claim))))) {
            taskFacade.failed(claim);
            return;
        }
        if (!taskFacade.complete(claim, job.hash()) || result.risks().isEmpty()) {
            return;
        }
        Map<String, RiskFinding> unique = new HashMap<>();
        for (RiskFinding f : result.risks()) {
            String key = digest(f.category() + new TreeSet<>(f.causeTaskIds()) + ":" + new TreeSet<>(f.affectedTaskIds()));
            unique.putIfAbsent(key, f);
        }
        Map<String, AiRisk> previous = riskRepository.findByProjectIdAndCurrentTrueAndFingerprintIn(project, unique.keySet()).stream()
            .collect(Collectors.toMap(AiRisk::getFingerprint, r -> r));
        Instant now = clock.instant();
        previous.values().forEach(r -> r.retire(now));
        riskRepository.flush();
        unique.forEach((key, f) -> {
            AiRisk old = previous.get(key);
            AiRisk row = riskRepository.save(new AiRisk(project, claim.token(), key, f, old, now));
            if (old == null || row.getSeverity().compareTo(old.getSeverity()) > 0) {
                notify(team, row, claim, now);
            }
        });
    }

    /**
     * Публикует уведомления для соответствующих участников проекта.
     */
    private void notify(Team team, AiRisk risk, TaskClaim claim, Instant now) {
        Set<UUID> recipients = new HashSet<>();
        for (TeamMember m : team.members().values()) {
            if (m.role() == Role.PROJECT_MANAGER) {
                recipients.add(m.userId());
            }
        }
        for (TaskSnapshot t : claim.group()) {
            if (!risk.getRelatedTasks().affectedTaskIds().contains(t.id())) {
                continue;
            }
            if (t.member() != null) {
                recipients.add(team.member(t.member()).userId());
            }
            team.members().values().stream().filter(m -> t.department().equals(m.departmentId()))
                .filter(m -> m.role() == Role.FOREMAN || m.role() == Role.DEPARTMENT_HEAD)
                .forEach(m -> recipients.add(m.userId()));
        }
        for (UUID user : recipients) {
            eventPublisher.publishEvent(new RiskDetected(risk.getId(), team.projectId(), risk.getId(), user, now));
        }
    }
}
