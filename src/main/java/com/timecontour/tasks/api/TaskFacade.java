package com.timecontour.tasks.api;

import java.time.*;
import java.util.*;
import java.math.BigDecimal;

public interface TaskFacade {
    record Note(Instant at,String text,LocalDate date,BigDecimal volume,Integer workers,BigDecimal downtime,String reason) {}
    record Snapshot(UUID id,String code,String title,String description,UUID department,UUID member,
                    String status,LocalDate start,LocalDate end,LocalDate expected,LocalDate actualEnd,
                    String blocked,String review,BigDecimal progress,BigDecimal plan,BigDecimal done,
                    String unit,Map<LocalDate,BigDecimal> output,List<Note> comments,List<UUID> related,Instant updated) {}
    record Claim(UUID project,UUID anchor,UUID token,List<Snapshot> group) {}
    record Link(UUID id,String code,String title,boolean readable) {}
    record Summary(Instant analyzedAt,Map<String,Long> states,long overdue,long blocked) {}

    List<UUID> candidates(UUID project);
    Claim claim(UUID project,UUID anchor);
    boolean needsAnalysis(Claim claim,String hash);
    boolean complete(Claim claim,String hash);
    void failed(Claim claim);
    Summary summary(UUID project);
    List<Link> links(UUID project,UUID user,Collection<UUID> ids);
}
