package com.timecontour.risks.internal.service;

import com.timecontour.projects.api.*;
import com.timecontour.tasks.api.TaskFacade;
import com.timecontour.tasks.api.TaskFacade.*;
import com.timecontour.ai.api.*;
import com.timecontour.risks.internal.domain.AiRisk;
import com.timecontour.risks.internal.repository.Risks;
import com.timecontour.risks.api.RiskDetected;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import java.security.*;
import java.nio.charset.StandardCharsets;

@Service
@Transactional
@RequiredArgsConstructor
public class RiskTransactions {
    private final TaskFacade tasks;
    private final ProjectAccess access;
    private final TaskMetricsCalculator metrics;
    private final Risks risks;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final ObjectMapper json;

    static class BudgetExhausted extends RuntimeException {}

    public record Job(Claim claim,RiskContext input,String hash) {}

    private String digest(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch(NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    private RiskContext context(Team team, Claim claim) {
        return metrics.context(team,claim.group(),LocalDate.now(clock.withZone(ZoneId.of(team.timezone()))));
    }

    public Job prepare(UUID project,UUID task) {
        var claim=tasks.claim(project,task);
        if (claim==null) return null;
        var input=context(access.snapshot(project),claim);
        String hash=digest(json.writeValueAsString(input));
        if (!tasks.needsAnalysis(claim,hash)) return null;
        if (!access.reserve(project,clock.instant())) {
            // Roll back the lease as well. This project will be checked on the next hourly tick.
            throw new BudgetExhausted();
        }
        return new Job(claim,input,hash);
    }

    public void commit(Job job,RiskAnalysis.Result result) {
        var claim=job.claim();
        UUID project=claim.project();
        access.lock(project);
        var team=access.snapshot(project);
        if (!job.hash().equals(digest(json.writeValueAsString(context(team,claim))))) {
            tasks.failed(claim);
            return;
        }
        if (!tasks.complete(claim,job.hash()) || result.risks().isEmpty()) return;
        Map<String,RiskAnalysis.Finding> unique=new HashMap<>();
        for (var f:result.risks()) {
            var key=digest(f.category()+new TreeSet<>(f.causeTaskIds())+":"+new TreeSet<>(f.affectedTaskIds()));
            unique.putIfAbsent(key,f);
        }
        var previous=risks.findByProjectIdAndCurrentTrueAndFingerprintIn(project,unique.keySet()).stream()
                .collect(Collectors.toMap(AiRisk::getFingerprint,r->r));
        Instant now=clock.instant();
        previous.values().forEach(r -> r.retire(now));
        risks.flush();
        unique.forEach((key,f) -> {
            var old=previous.get(key);
            var row=risks.save(new AiRisk(project,claim.token(),key,f,old,now));
            if (old==null || row.getSeverity().compareTo(old.getSeverity())>0) notify(team,row,claim,now);
        });
    }

    private void notify(Team team,AiRisk risk,Claim claim,Instant now) {
        Set<UUID> recipients=new HashSet<>();
        for (var m:team.members().values()) if (m.role()==Role.PROJECT_MANAGER) recipients.add(m.userId());
        for (var t:claim.group()) {
            if (!risk.getRelatedTasks().affectedTaskIds().contains(t.id())) continue;
            if (t.member()!=null) recipients.add(team.member(t.member()).userId());
            team.members().values().stream().filter(m -> t.department().equals(m.departmentId()))
                    .filter(m -> m.role()==Role.FOREMAN || m.role()==Role.DEPARTMENT_HEAD)
                    .forEach(m -> recipients.add(m.userId()));
        }
        for (var user:recipients) events.publishEvent(new RiskDetected(risk.getId(),team.projectId(),risk.getId(),user,now));
    }
}
