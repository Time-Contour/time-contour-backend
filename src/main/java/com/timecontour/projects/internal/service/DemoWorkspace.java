package com.timecontour.projects.internal.service;

import com.timecontour.identity.api.DemoUserProvisioner;
import com.timecontour.projects.api.DemoCreated;
import com.timecontour.projects.internal.dto.DepartmentRequest;
import com.timecontour.projects.internal.dto.MemberAssignmentRequest;
import com.timecontour.projects.internal.dto.ProjectCreateRequest;
import java.time.*;
import java.time.LocalDate;
import java.util.*;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import static com.timecontour.projects.api.Role.*;

@Component
@Profile("local")
@ConditionalOnProperty(name = "app.demo", matchIfMissing = true)
@RequiredArgsConstructor
class DemoWorkspace implements ApplicationRunner {
    private final DemoUserProvisioner accounts;
    private final OrganizationService org;
    private final ApplicationEventPublisher events;

    /**
     * Находит или создаёт демонстрационную учётную запись.
     */
    private UUID account(String login, String name, String surname) {
        return accounts.ensureDemoUser(login + "@time-contour.local", name, surname, "DemoPassword!2026");
    }

    /**
     * Создаёт демонстрационный проект и его участников при локальном запуске.
     */
    @Transactional
    public void run(ApplicationArguments args) {
        UUID admin = account("admin", "Ирина", "Демина");
        if (org.hasCode("ZHK-SEVERNY")) {
            return;
        }
        LocalDate today = LocalDate.now(ZoneId.of("Europe/Moscow"));
        UUID user = account("manager", "Алексей", "Орлов");
        UUID project = org.create(admin, new ProjectCreateRequest("ZHK-SEVERNY", "ЖК Северный", today.minusDays(10),
            today.plusMonths(3), "Europe/Moscow", user, "Москва", "Демонстрационный проект"));
        UUID manager = org.tree(user, project).memberId();
        UUID site = org.addUnit(user, project, new DepartmentRequest("CONSTRUCTION", "Строительное производство", "CONSTRUCTION"));
        UUID supply = org.addUnit(user, project, new DepartmentRequest("SUPPLY", "Снабжение", "OTHER"));
        UUID foreman = org.assign(user, project, new MemberAssignmentRequest(account("foreman", "Дмитрий", "Соколов"), FOREMAN, site, manager));
        UUID lead = org.assign(user, project, new MemberAssignmentRequest(account("brigadier", "Павел", "Кузнецов"), BRIGADIER, site, foreman));
        UUID worker = org.assign(user, project, new MemberAssignmentRequest(account("worker", "Иван", "Миронов"), WORKER, site, lead));
        UUID head = org.assign(user, project, new MemberAssignmentRequest(account("supply", "Елена", "Морозова"), DEPARTMENT_HEAD, supply, manager));
        UUID design = org.addUnit(user, project, new DepartmentRequest("DESIGN", "Проектирование", "OTHER"));
        UUID finance = org.addUnit(user, project, new DepartmentRequest("FINANCE", "Экономический отдел", "OTHER"));
        org.addUnit(user, project, new DepartmentRequest("PREPARATION", "Подготовка площадки", "OTHER"));
        org.assign(user, project, new MemberAssignmentRequest(account("design", "Мария", "Волкова"), DEPARTMENT_HEAD, design, manager));
        org.assign(user, project, new MemberAssignmentRequest(account("finance", "Анна", "Петрова"), DEPARTMENT_HEAD, finance, manager));
        events.publishEvent(new DemoCreated(project, user, site, supply, lead, worker, head, today));
    }
}
