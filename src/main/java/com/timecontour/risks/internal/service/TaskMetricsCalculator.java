package com.timecontour.risks.internal.service;

import java.time.*;
import java.util.*;
import java.math.*;
import com.timecontour.tasks.api.TaskFacade.*;
import com.timecontour.ai.api.RiskContext;
import com.timecontour.projects.api.Team;
import org.springframework.stereotype.Component;

@Component
class TaskMetricsCalculator {
    RiskContext context(Team team,List<Snapshot> rows,LocalDate today) {
        return new RiskContext("group-v1",today,rows.stream().map(t -> fact(team,t,today)).toList());
    }

    private RiskContext.Fact fact(Team team, Snapshot t, LocalDate today) {
        var d=team.department(t.department());
        var forecast=t.actualEnd()!=null ? t.actualEnd() : t.expected();
        RiskContext.Volume volume=null;
        if (d.construction()) {
            BigDecimal remaining=t.plan().subtract(t.done());
            var shifts=new TreeMap<>(t.output());
            var sum=shifts.values().stream().reduce(BigDecimal.ZERO,BigDecimal::add);
            var daily=divide(sum,shifts.size());
            var start=t.start().isAfter(today)?t.start():today;
            var required=divide(remaining,days(start,t.end()));
            volume=new RiskContext.Volume(t.plan(),t.done(),t.unit(),remaining,daily,required,
                    shifts.isEmpty()?null:shifts.lastKey(),List.copyOf(shifts.values()));
            if (remaining.signum()>0 && daily!=null && daily.signum()>0) {
                var count=remaining.divide(daily,0,RoundingMode.CEILING);
                if (count.compareTo(BigDecimal.valueOf(36500))<0) forecast=plus(start,count.intValue()-1);
            }
        }
        var comments=t.comments().stream().map(c -> c.at()+" "+clean(c.text())+
                (c.volume()==null?"":" Смена "+c.date()+", объём "+c.volume()+", рабочих "+c.workers()+
                        ", простой "+c.downtime()+" "+clean(c.reason()))).toList();
        return new RiskContext.Fact(t.id(),clean(t.code()),clean(t.title()),clean(t.description()),clean(d.name()),d.kind(),
                t.status(),t.start(),t.end(),t.expected(),forecast,t.progress(),clean(t.blocked()),clean(t.review()),
                t.related(),volume,comments);
    }

    private static BigDecimal divide(BigDecimal amount,long days) {
        return days<=0 ? null : amount.divide(BigDecimal.valueOf(days),3,RoundingMode.HALF_UP);
    }

    static long days(LocalDate a,LocalDate b) {
        long length=Math.max(0,b.toEpochDay()-a.toEpochDay()+1);
        long total=length/7*5;
        for (int i=0;i<length%7;i++) if (a.plusDays(i).getDayOfWeek().getValue()<=5) total++;
        return total;
    }

    static LocalDate plus(LocalDate date,int days) {
        while (date.getDayOfWeek().getValue()>5) date=date.plusDays(1);
        date=date.plusWeeks(days/5);
        for (int i=0;i<days%5;i++) {
            date=date.plusDays(1);
            if (date.getDayOfWeek()==DayOfWeek.SATURDAY) date=date.plusDays(2);
        }
        return date;
    }

    private static String clean(String value) {
        if (value==null) return null;
        String s=value.replaceAll("\\S+@\\S+|\\+?\\d[() \\d-]{8,}\\d|(?i)(?:bearer |sk-)\\S+","[скрыто]");
        return s.substring(0,Math.min(350,s.length()));
    }
}
