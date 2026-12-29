package com.timecontour.risks.internal.service;

import com.timecontour.projects.api.*;
import com.timecontour.tasks.api.TaskFacade;
import com.timecontour.ai.api.RiskAnalysis;
import com.timecontour.risks.internal.domain.AiRisk;
import com.timecontour.risks.internal.domain.AiRisk.*;
import com.timecontour.risks.internal.dto.RiskView;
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
        return feed(user,id,null,status,severity,category,true,page);
    }

    public Feed history(UUID user,UUID id,UUID task,Status status,Severity severity,Boolean current,Integer page) {
        allow(access.read(id,user).actor()!=null);
        require(!tasks.links(id,user,List.of(task)).isEmpty(),"Проверьте задачу.");
        return feed(user,id,task,status,severity,null,current,page);
    }

    private Feed feed(UUID user,UUID id,UUID task,Status status,Severity severity,String category,Boolean current,Integer page) {
        var t=access.read(id,user);
        allow(t.actor()!=null);
        require(page==null || page>=0 && page<100000,"Проверьте номер страницы.");
        Specification<AiRisk> spec=(r,q,b) -> b.equal(r.get("projectId"),id);
        if (current!=null) spec=spec.and((r,q,b) -> b.equal(r.get("current"),current));
        if (status!=null) spec=spec.and((r,q,b) -> b.equal(r.get("status"),status));
        if (severity!=null) spec=spec.and((r,q,b) -> b.equal(r.get("severity"),severity));
        if (category!=null) spec=spec.and((r,q,b) -> b.equal(r.get("category"),category));
        if (task!=null) spec=spec.and((r,q,b) -> b.or(b.equal(r.get("taskId"),task),
                b.like(r.get("relatedTasks").cast(String.class),"%"+task+"%")));
        var result=risks.findAll(spec,PageRequest.of(page==null?0:page,20,Sort.by("lastDetectedAt","id").descending()));
        var ids=new HashSet<UUID>();
        result.forEach(r -> {
            ids.addAll(r.getRelatedTasks().causeTaskIds());
            ids.addAll(r.getRelatedTasks().affectedTaskIds());
        });
        return new Feed(result.stream().map(RiskView::of).toList(),result.getTotalElements(),
                tasks.links(id,user,ids),tasks.summary(id),manages(t),ai.provider());
    }

    @Transactional
    public void change(UUID user,UUID id,UUID risk,Change input) {
        allow(manages(access.write(id,user)));
        var row=risks.findByProjectIdAndId(id,risk).orElseThrow(Checks::missing);
        conflict(row.isCurrent(),"Откройте актуальную версию риска.");
        if (row.getStatus()!=input.status()) row.change(input.status(),clock.instant());
    }
}
