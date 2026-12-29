package com.timecontour.risks.internal.service;

import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.tasks.api.TaskFacade;
import com.timecontour.ai.api.RiskAnalysis;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Service;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class RiskScheduler {
    private final ProjectAccess projects;
    private final TaskFacade tasks;
    private final RiskTransactions transactions;
    private final RiskAnalysis ai;

    @Configuration
    @ConditionalOnProperty(name="app.scheduling",matchIfMissing=true)
    @EnableScheduling
    static class Schedule {}

    @Scheduled(fixedDelayString="PT1H",initialDelayString="PT10S")
    public void run() {
        for (var project:projects.projectIds()) {
            var handled=new HashSet<UUID>();
            for (var id:tasks.candidates(project)) {
                if (handled.contains(id)) continue;
                RiskTransactions.Job job=null;
                try {
                    job=transactions.prepare(project,id);
                    if (job==null) continue;
                    job.claim().group().forEach(t -> handled.add(t.id()));
                    var result=ai.analyze(job.input());
                    transactions.commit(job,result);
                } catch (RiskTransactions.BudgetExhausted exhausted) {
                    break;
                } catch (RuntimeException error) {
                    log.warn("Risk analysis project={} task={} error={}",project,id,error.getClass().getSimpleName());
                    if (job!=null) tasks.failed(job.claim());
                }
            }
        }
    }
}
