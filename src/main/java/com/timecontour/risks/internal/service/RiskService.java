package com.timecontour.risks.internal.service;

import com.timecontour.projects.api.*;
import com.timecontour.tasks.api.TaskFacade;
import com.timecontour.ai.api.RiskAnalysis;
import com.timecontour.risks.internal.entity.AiRisk;
import com.timecontour.risks.internal.entity.AiRisk.*;
import com.timecontour.risks.internal.mapper.RiskMapper;
import com.timecontour.risks.internal.dto.RiskView.*;
import com.timecontour.risks.internal.repository.Risks;
import com.timecontour.shared.Checks;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.time.Clock;
import static com.timecontour.shared.Checks.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly=true)
public class RiskService {
    private final ProjectAccess access;
    private final TaskFacade tasks;
    private final RiskAnalysis ai;
    private final Risks risks;
    private final Clock clock;

    private boolean manages(Team t) { return t.manager() || t.role()==Role.FOREMAN; }

    public Feed list(UUID user,UUID id,Status status,Severity severity,String category,Integer page) {
        return feed(access.read(id,user),null,status,severity,category,true,page);
    }

    public Feed history(UUID user,UUID id,UUID task,Status status,Severity severity,Boolean current,Integer page) {
        return feed(access.read(id,user),task,status,severity,null,current,page);
    }

    private static Specification<AiRisk> concerns(UUID task) {
        return (r, q, b) -> b.or(b.equal(r.get("taskId"), task),
                b.like(r.get("relatedTasks").cast(String.class), "%" + task + "%"));
    }

    public List<Preview> preview(UUID user, UUID project, UUID task) {
        allow(access.participant(project, user));
        require(tasks.exists(project, task), "Проверьте задачу.");
        Specification<AiRisk> current = (r, q, b) -> b.and(
                b.equal(r.get("projectId"), project), b.isTrue(r.get("current")));
        return risks.findBy(current.and(concerns(task)), query -> query.as(Preview.class)
                .sortBy(Sort.by("lastDetectedAt", "id").descending()).limit(1).all());
    }

    private Feed feed(Team t,UUID task,Status status,Severity severity,String category,Boolean current,Integer page) {
        allow(t.actor()!=null);
        var id = t.projectId();
        if (task != null) require(tasks.exists(id, task), "Проверьте задачу.");
        require(page==null || page>=0 && page<100000,"Проверьте номер страницы.");
        Specification<AiRisk> spec=(r,q,b) -> b.equal(r.get("projectId"),id);
        if (current!=null) spec=spec.and((r,q,b) -> b.equal(r.get("current"),current));
        if (status!=null) spec=spec.and((r,q,b) -> b.equal(r.get("status"),status));
        if (severity!=null) spec=spec.and((r,q,b) -> b.equal(r.get("severity"),severity));
        if (category!=null) spec=spec.and((r,q,b) -> b.equal(r.get("category"),category));
        if (task!=null) spec=spec.and(concerns(task));
        var result=risks.findAll(spec,PageRequest.of(page==null?0:page,20,Sort.by("lastDetectedAt","id").descending()));
        var ids=new HashSet<UUID>();
        result.forEach(r -> {
            ids.addAll(r.getRelatedTasks().causeTaskIds());
            ids.addAll(r.getRelatedTasks().affectedTaskIds());
        });
        return new Feed(result.stream().map(RiskMapper::of).toList(),result.getTotalElements(),
                tasks.links(t,ids),tasks.summary(t),manages(t),ai.provider());
    }

    @Transactional
    public void change(UUID user,UUID id,UUID risk,Change input) {
        allow(manages(access.write(id,user)));
        var row=risks.findByProjectIdAndId(id,risk).orElseThrow(Checks::missing);
        conflict(row.isCurrent(),"Откройте актуальную версию риска.");
        if (row.getStatus()!=input.status()) row.change(input.status(),clock.instant());
    }
}
