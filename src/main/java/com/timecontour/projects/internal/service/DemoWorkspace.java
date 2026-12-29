package com.timecontour.projects.internal.service;

import com.timecontour.identity.api.DemoUserProvisioner;
import com.timecontour.projects.internal.dto.Organization.*;
import com.timecontour.projects.api.DemoCreated;
import org.springframework.context.ApplicationEventPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;
import static com.timecontour.projects.api.Role.*;

@Component
@Profile("local")
@ConditionalOnProperty(name="app.demo",matchIfMissing=true)
@RequiredArgsConstructor
class DemoWorkspace implements ApplicationRunner {
    private final DemoUserProvisioner accounts;
    private final OrganizationService org;
    private final ApplicationEventPublisher events;

    private UUID account(String login,String name,String surname) {
        return accounts.ensureDemoUser(login+"@time-contour.local",name,surname,"DemoPassword!2026");
    }

    @Transactional
    public void run(ApplicationArguments args) {
        UUID admin=account("admin","Ирина","Демина");
        if (org.hasCode("ZHK-SEVERNY")) return;
        var today=LocalDate.now(ZoneId.of("Europe/Moscow"));
        var user=account("manager","Алексей","Орлов");
        var project=org.create(admin,new Create("ZHK-SEVERNY","ЖК Северный",today.minusDays(10),
                today.plusMonths(3),"Europe/Moscow",user,"Москва","Демонстрационный проект"));
        var manager=org.tree(user,project).memberId();
        var site=org.addUnit(user,project,new Unit("CONSTRUCTION","Строительное производство","CONSTRUCTION"));
        var supply=org.addUnit(user,project,new Unit("SUPPLY","Снабжение","OTHER"));
        var foreman=org.assign(user,project,new Assignment(account("foreman","Дмитрий","Соколов"),FOREMAN,site,manager));
        var lead=org.assign(user,project,new Assignment(account("brigadier","Павел","Кузнецов"),BRIGADIER,site,foreman));
        var worker=org.assign(user,project,new Assignment(account("worker","Иван","Миронов"),WORKER,site,lead));
        var head=org.assign(user,project,new Assignment(account("supply","Елена","Морозова"),DEPARTMENT_HEAD,supply,manager));
        var design=org.addUnit(user,project,new Unit("DESIGN","Проектирование","OTHER"));
        var finance=org.addUnit(user,project,new Unit("FINANCE","Экономический отдел","OTHER"));
        org.addUnit(user,project,new Unit("PREPARATION","Подготовка площадки","OTHER"));
        org.assign(user,project,new Assignment(account("design","Мария","Волкова"),DEPARTMENT_HEAD,design,manager));
        org.assign(user,project,new Assignment(account("finance","Анна","Петрова"),DEPARTMENT_HEAD,finance,manager));
        events.publishEvent(new DemoCreated(project,user,site,supply,lead,worker,head,today));
    }
}
