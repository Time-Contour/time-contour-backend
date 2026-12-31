package com.timecontour.risks.internal.service.impl;

import com.timecontour.shared.Pagination;
import com.timecontour.ai.api.RiskAnalysis;
import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.projects.api.Role;
import com.timecontour.projects.api.Team;
import com.timecontour.risks.internal.dto.RiskFeed;
import com.timecontour.risks.internal.dto.RiskOverview;
import com.timecontour.risks.internal.dto.SeverityTotal;
import com.timecontour.risks.internal.dto.RiskPreview;
import com.timecontour.risks.internal.dto.RiskStatusRequest;
import com.timecontour.risks.internal.entity.AiRisk;
import com.timecontour.risks.internal.entity.AiRisk.*;
import com.timecontour.risks.internal.mapper.RiskMapper;
import com.timecontour.risks.internal.repository.RiskRepository;
import com.timecontour.risks.internal.service.RiskService;
import com.timecontour.shared.Checks;
import com.timecontour.tasks.api.BeforeTaskDelete;
import com.timecontour.tasks.api.TaskFacade;

import java.time.Clock;
import java.util.EnumMap;
import java.util.Map;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.timecontour.shared.Checks.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RiskServiceImpl implements RiskService {
    private final ProjectAccess projectAccess;
    private final RiskMapper riskMapper;
    private final TaskFacade taskFacade;
    private final RiskAnalysis riskAnalysis;
    private final RiskRepository riskRepository;
    private final Clock clock;
    private final Pagination pagination;

    /**
     * Проверяет право пользователя управлять рисками.
     */
    private boolean manages(Team team) {
        return team.manager() || team.role() == Role.FOREMAN;
    }

    /**
     * Возвращает страницу актуальных рисков доступного пользователю проекта с фильтрами по статусу и критичности.
     */
    public RiskFeed list(UUID user, UUID id, Status status, Severity severity, Integer page) {
        return feed(projectAccess.read(id, user), null, status, severity, true, page);
    }

    /** Считает актуальные риски без загрузки карточек и связанных задач. */
    @Override
    public RiskOverview summary(UUID userId, UUID projectId) {
        Team team = projectAccess.read(projectId, userId);
        allow(team.actor() != null);
        Map<Severity, Long> counts = new EnumMap<>(Severity.class);
        long total = 0;
        for (SeverityTotal group : riskRepository.countBySeverity(projectId)) {
            counts.put(group.severity(), group.amount());
            total += group.amount();
        }
        return new RiskOverview(total, taskFacade.summary(team), Map.copyOf(counts));
    }

    /**
     * Возвращает историю рисков выбранной задачи.
     */
    public RiskFeed history(UUID user, UUID id, UUID task, Status status, Severity severity, Boolean current, Integer page) {
        return feed(projectAccess.read(id, user), task, status, severity, current, page);
    }

    /**
     * Формирует фильтр рисков по затронутым и связанным задачам.
     */
    private static Specification<AiRisk> concerns(UUID task) {
        return (root, query, builder) -> builder.like(root.get("relatedTasks").cast(String.class), "%" + task + "%");
    }

    /** Защищает связи из всех версий риска при удалении задачи под блокировкой проекта. */
    @EventListener
    public void beforeTaskDelete(BeforeTaskDelete event) {
        Specification<AiRisk> project = (root, query, builder) -> builder.equal(root.get("projectId"), event.projectId());
        conflict(!riskRepository.exists(project.and(concerns(event.taskId()))), "Задача упоминается в истории рисков.");
    }

    /** Возвращает последний актуальный риск, связанный с задачей. */
    public List<RiskPreview> preview(UUID user, UUID project, UUID task) {
        allow(projectAccess.participant(project, user));
        require(taskFacade.exists(project, task), "Проверьте задачу.");
        Specification<AiRisk> current = (r, q, b) -> b.and(
            b.equal(r.get("projectId"), project), b.isTrue(r.get("current")));
        return riskRepository.findBy(current.and(concerns(task)), query -> query.as(RiskPreview.class)
            .sortBy(Sort.by("createdAt", "id").descending()).limit(1).all());
    }

    /**
     * Загружает страницу рисков с учётом фильтров и ссылками на связанные задачи.
     */
    private RiskFeed feed(Team team, UUID task, Status status, Severity severity, Boolean current, Integer page) {
        allow(team.actor() != null);
        UUID id = team.projectId();
        if (task != null) {
            require(taskFacade.exists(id, task), "Проверьте задачу.");
        }
        Specification<AiRisk> spec = (r, q, b) -> b.equal(r.get("projectId"), id);
        if (current != null) {
            spec = spec.and((r, q, b) -> b.equal(r.get("current"), current));
        }
        if (status != null) {
            spec = spec.and((r, q, b) -> b.equal(r.get("status"), status));
        }
        if (severity != null) {
            spec = spec.and((r, q, b) -> b.equal(r.get("severity"), severity));
        }
        if (task != null) {
            spec = spec.and(concerns(task));
        }
        Page<AiRisk> result = riskRepository.findAll(spec, pagination.request(page, Sort.by("createdAt", "id").descending()));
        HashSet<UUID> ids = new HashSet<>();
        result.forEach(r -> {
            ids.addAll(r.getRelatedTasks().causeTaskIds());
            ids.addAll(r.getRelatedTasks().affectedTaskIds());
        });
        return new RiskFeed(result.stream().map(riskMapper::of).toList(), result.getTotalElements(),
            taskFacade.links(team, ids), taskFacade.summary(team), manages(team), riskAnalysis.provider());
    }

    /**
     * Изменяет статус актуального риска после проверки права управления рисками проекта.
     */
    @Transactional
    public void change(UUID user, UUID id, UUID risk, RiskStatusRequest input) {
        allow(manages(projectAccess.write(id, user)));
        AiRisk riskEntity = riskRepository.findByProjectIdAndId(id, risk).orElseThrow(Checks::missing);
        conflict(riskEntity.isCurrent(), "Откройте актуальную версию риска.");
        conflict(input.version() == null || input.version() == riskEntity.getVersion(),
            "Статус риска уже изменился. Обновите список рисков.");
        if (riskEntity.getStatus() != input.status()) {
            riskEntity.change(input.status(), clock.instant());
        }
    }
}
