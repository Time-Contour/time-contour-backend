package com.timecontour.projects.internal.service;

import com.timecontour.projects.api.DepartmentKind;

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
    private final DemoUserProvisioner demoUserProvisioner;
    private final OrganizationService organizationService;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Находит или создаёт демонстрационную учётную запись.
     */
    private UUID account(String login, String name, String surname) {
        return demoUserProvisioner.ensureDemoUser(login + "@time-contour.local", name, surname, "DemoPassword!2026");
    }

    /**
     * Создаёт демонстрационный проект и его участников при локальном запуске.
     */
    @Transactional
    public void run(ApplicationArguments args) {
        UUID admin = account("admin", "Ирина", "Демина");
        if (organizationService.hasCode("ZHK-SEVERNY")) {
            return;
        }
        LocalDate today = LocalDate.now(ZoneId.of("Europe/Moscow"));
        UUID user = account("manager", "Алексей", "Орлов");
        UUID project = organizationService.create(admin, new ProjectCreateRequest("ZHK-SEVERNY", "ЖК Северный", today.minusDays(10),
            today.plusMonths(3), "Europe/Moscow", user, "Москва", "Демонстрационный проект"));
        UUID manager = organizationService.tree(user, project).memberId();
        UUID site = organizationService.addUnit(user, project, new DepartmentRequest("CONSTRUCTION", "Строительное производство", DepartmentKind.CONSTRUCTION));
        UUID supply = organizationService.addUnit(user, project, new DepartmentRequest("SUPPLY", "Снабжение", DepartmentKind.OTHER));
        UUID foremanUserId = account("foreman", "Дмитрий", "Соколов");
        UUID foreman = organizationService.assign(user, project, new MemberAssignmentRequest(foremanUserId, FOREMAN, site, manager));
        UUID lead = organizationService.assign(user, project, new MemberAssignmentRequest(account("brigadier", "Павел", "Кузнецов"), BRIGADIER, site, foreman));
        UUID worker = organizationService.assign(user, project, new MemberAssignmentRequest(account("worker", "Иван", "Миронов"), WORKER, site, lead));
        UUID head = organizationService.assign(user, project, new MemberAssignmentRequest(account("supply", "Елена", "Морозова"), DEPARTMENT_HEAD, supply, manager));
        UUID design = organizationService.addUnit(user, project, new DepartmentRequest("DESIGN", "Проектирование", DepartmentKind.OTHER));
        UUID finance = organizationService.addUnit(user, project, new DepartmentRequest("FINANCE", "Экономический отдел", DepartmentKind.OTHER));
        organizationService.addUnit(user, project, new DepartmentRequest("PREPARATION", "Подготовка площадки", DepartmentKind.OTHER));
        organizationService.assign(user, project, new MemberAssignmentRequest(account("design", "Мария", "Волкова"), DEPARTMENT_HEAD, design, manager));
        organizationService.assign(user, project, new MemberAssignmentRequest(account("finance", "Анна", "Петрова"), DEPARTMENT_HEAD, finance, manager));
        eventPublisher.publishEvent(new DemoCreated(project, user, site, supply, lead, worker, head, foremanUserId, today));
    }
}
