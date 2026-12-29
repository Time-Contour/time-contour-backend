package com.timecontour.risks.internal.service.impl;

import com.timecontour.ai.api.RiskAnalysis;
import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.projects.api.Role;
import com.timecontour.projects.api.Team;
import com.timecontour.risks.internal.dto.RiskFeed;
import com.timecontour.risks.internal.dto.RiskPreview;
import com.timecontour.risks.internal.dto.RiskStatusRequest;
import com.timecontour.risks.internal.entity.AiRisk;
import com.timecontour.risks.internal.entity.AiRisk.*;
import com.timecontour.risks.internal.mapper.RiskMapper;
import com.timecontour.risks.internal.repository.RiskRepository;
import com.timecontour.risks.internal.service.RiskService;
import com.timecontour.shared.Checks;
import com.timecontour.tasks.api.TaskFacade;
import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.timecontour.shared.Checks.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RiskServiceImpl implements RiskService {
    private final ProjectAccess access;
    private final TaskFacade tasks;
    private final RiskAnalysis ai;
    private final RiskRepository riskRepository;
    private final Clock clock;

    /**
     * Checks whether the actor may manage risks.
     */
    private boolean manages(Team t) {
        return t.manager() || t.role() == Role.FOREMAN;
    }

    /**
     * Returns the resources visible to the requesting user.
     */
    public RiskFeed list(UUID user, UUID id, Status status, Severity severity, String category, Integer page) {
        return feed(access.read(id, user), null, status, severity, category, true, page);
    }

    /**
     * Returns the risk history associated with the selected task.
     */
    public RiskFeed history(UUID user, UUID id, UUID task, Status status, Severity severity, Boolean current, Integer page) {
        return feed(access.read(id, user), task, status, severity, null, current, page);
    }

    /**
     * Builds a risk filter covering both directly affected and related tasks.
     */
    private static Specification<AiRisk> concerns(UUID task) {
        return (r, q, b) -> b.or(b.equal(r.get("taskId"), task),
            b.like(r.get("relatedTasks").cast(String.class), "%" + task + "%"));
    }

    /**
     * Returns a lightweight preview of the latest current risk associated with the task.
     */
    public List<RiskPreview> preview(UUID user, UUID project, UUID task) {
        allow(access.participant(project, user));
        require(tasks.exists(project, task), "Проверьте задачу.");
        Specification<AiRisk> current = (r, q, b) -> b.and(
            b.equal(r.get("projectId"), project), b.isTrue(r.get("current")));
        return riskRepository.findBy(current.and(concerns(task)), query -> query.as(RiskPreview.class)
            .sortBy(Sort.by("lastDetectedAt", "id").descending()).limit(1).all());
    }

    /**
     * Loads a filtered and paginated risk feed with related task links.
     */
    private RiskFeed feed(Team t, UUID task, Status status, Severity severity, String category, Boolean current, Integer page) {
        allow(t.actor() != null);
        UUID id = t.projectId();
        if (task != null) {
            require(tasks.exists(id, task), "Проверьте задачу.");
        }
        require(page == null || page >= 0 && page < 100000, "Проверьте номер страницы.");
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
        if (category != null) {
            spec = spec.and((r, q, b) -> b.equal(r.get("category"), category));
        }
        if (task != null) {
            spec = spec.and(concerns(task));
        }
        Page<AiRisk> result = riskRepository.findAll(spec, PageRequest.of(page == null ? 0 : page, 20, Sort.by("lastDetectedAt", "id").descending()));
        HashSet<UUID> ids = new HashSet<UUID>();
        result.forEach(r -> {
            ids.addAll(r.getRelatedTasks().causeTaskIds());
            ids.addAll(r.getRelatedTasks().affectedTaskIds());
        });
        return new RiskFeed(result.stream().map(RiskMapper::of).toList(), result.getTotalElements(),
            tasks.links(t, ids), tasks.summary(t), manages(t), ai.provider());
    }

    /**
     * Applies the requested change after checking permissions and current state.
     */
    @Transactional
    public void change(UUID user, UUID id, UUID risk, RiskStatusRequest input) {
        allow(manages(access.write(id, user)));
        AiRisk row = riskRepository.findByProjectIdAndId(id, risk).orElseThrow(Checks::missing);
        conflict(row.isCurrent(), "Откройте актуальную версию риска.");
        if (row.getStatus() != input.status()) {
            row.change(input.status(), clock.instant());
        }
    }
}
