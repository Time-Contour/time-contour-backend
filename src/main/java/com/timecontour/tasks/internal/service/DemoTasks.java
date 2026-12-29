package com.timecontour.tasks.internal.service;

import com.timecontour.tasks.internal.dto.TaskInput;
import com.timecontour.projects.api.DemoCreated;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.util.Set;

@Component
@Profile("local")
@RequiredArgsConstructor
class DemoTasks {
    private final TaskService tasks;

    @EventListener
    void created(DemoCreated demo) {
        var user=demo.user();
        var project=demo.project();
        var site=demo.site();
        var supply=demo.supply();
        var lead=demo.lead();
        var worker=demo.worker();
        var head=demo.head();
        var today=demo.today();
        var delivery=tasks.create(user,project,new TaskInput(supply,head,"S-001","Закупить плитку",null,null,
                today.plusDays(2),today.plusDays(7),"Поставщик перенёс отгрузку","BLOCKED",null,null,null,null,null));
        var floor=tasks.create(user,project,new TaskInput(site,worker,"W-002","Укладка плитки в коридоре",
                "Подготовить основание и уложить плитку",today.plusDays(3),today.plusDays(8),null,null,null,
                BigDecimal.valueOf(200),"м²","1 этаж",null,Set.of(delivery)));
        tasks.create(user,project,new TaskInput(site,lead,"W-003","Затирка швов",null,today.plusDays(9),
                today.plusDays(10),null,null,null,BigDecimal.valueOf(200),"м²",null,null,Set.of(floor)));
    }
}
