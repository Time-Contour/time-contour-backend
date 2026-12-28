package com.timecontour.construction.internal.infrastructure.seed;

import com.timecontour.construction.internal.projects.application.port.out.DepartmentStore;
import com.timecontour.construction.internal.projects.application.port.out.ProjectMemberStore;
import com.timecontour.construction.internal.projects.application.port.out.ProjectStore;
import com.timecontour.construction.internal.projects.domain.Department;
import com.timecontour.construction.internal.projects.domain.Project;
import com.timecontour.construction.internal.projects.domain.ProjectMember;
import com.timecontour.construction.internal.projects.domain.ProjectRole;
import com.timecontour.construction.internal.risks.domain.service.RiskCalculator;
import com.timecontour.construction.internal.tasks.application.port.out.DepartmentTaskStore;
import com.timecontour.construction.internal.tasks.domain.DepartmentTask;
import com.timecontour.construction.internal.tasks.domain.DepartmentTaskStatus;
import com.timecontour.construction.internal.works.application.port.out.WorkDependencyStore;
import com.timecontour.construction.internal.works.application.port.out.WorkItemStore;
import com.timecontour.construction.internal.works.application.port.out.WorkReportStore;
import com.timecontour.construction.internal.works.domain.WorkDependency;
import com.timecontour.construction.internal.works.domain.WorkItem;
import com.timecontour.construction.internal.works.domain.WorkReport;
import com.timecontour.construction.internal.works.domain.WorkStatus;
import com.timecontour.identity.api.DemoUserProvisioner;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Component
@Profile("local")
@RequiredArgsConstructor
public class DemoDataSeeder implements ApplicationRunner {
    private static final String DEMO_PASSWORD = "DemoPassword!2026";
    private static final String PROJECT_CODE = "ZHK-SEVERNY";

    private final DemoUserProvisioner userProvisioner;
    private final ProjectStore projectRepository;
    private final ProjectMemberStore projectMemberRepository;
    private final DepartmentStore departmentRepository;
    private final WorkItemStore workItemRepository;
    private final WorkReportStore workReportRepository;
    private final WorkDependencyStore workDependencyRepository;
    private final DepartmentTaskStore departmentTaskRepository;
    private final Clock clock;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (projectRepository.findByCode(PROJECT_CODE).isPresent()) {
            return;
        }

        UUID managerId = demoUser("manager@time-contour.local", "Алексей", "Орлов");
        UUID foremanId = demoUser("foreman@time-contour.local", "Дмитрий", "Соколов");
        UUID brigadierId = demoUser("brigadier@time-contour.local", "Павел", "Кузнецов");
        UUID designerId = demoUser("design@time-contour.local", "Мария", "Волкова");
        UUID supplyId = demoUser("supply@time-contour.local", "Елена", "Морозова");
        UUID financeId = demoUser("finance@time-contour.local", "Анна", "Петрова");

        LocalDate today = LocalDate.now(clock);
        Project project = projectRepository.save(Project.builder()
                .code(PROJECT_CODE)
                .name("ЖК Северный")
                .location("Москва, Россия")
                .description("Демонстрационный проект для проверки сроков, обеспечения и сменных отчётов.")
                .planStartDate(today.minusDays(24))
                .planEndDate(today.plusDays(45))
                .timezone("Europe/Moscow")
                .build());

        Department design = departmentRepository.save(Department.builder()
                .project(project).code("DESIGN").name("Проектирование").build());
        Department supply = departmentRepository.save(Department.builder()
                .project(project).code("SUPPLY").name("Снабжение").build());
        Department preparation = departmentRepository.save(Department.builder()
                .project(project).code("PREPARATION").name("Подготовка площадки").build());
        Department finance = departmentRepository.save(Department.builder()
                .project(project).code("FINANCE").name("Экономический отдел").build());

        addMember(project, managerId, ProjectRole.PROJECT_MANAGER, null);
        addMember(project, foremanId, ProjectRole.FOREMAN, null);
        addMember(project, brigadierId, ProjectRole.BRIGADIER, null);
        addMember(project, designerId, ProjectRole.DEPARTMENT_MEMBER, design);
        addMember(project, supplyId, ProjectRole.DEPARTMENT_HEAD, supply);
        addMember(project, financeId, ProjectRole.DEPARTMENT_MEMBER, finance);

        WorkItem base = workItemRepository.save(work(project, "W-001", "Подготовка основания коридора",
                "Корпус А, этаж 2", "м²", "200", "200", today.minusDays(17), today.minusDays(11),
                WorkStatus.ACCEPTED, foremanId, brigadierId, "Отделочники №1"));
        WorkItem tile = workItemRepository.save(work(project, "W-002", "Укладка плитки в коридоре",
                "Корпус А, этаж 2", "м²", "200", "60", today.minusDays(5),
                RiskCalculator.addWorkingDays(today, 5),
                WorkStatus.IN_PROGRESS, foremanId, brigadierId, "Отделочники №1"));
        WorkItem cable = workItemRepository.save(work(project, "W-003", "Прокладка кабеля",
                "Корпус А, этаж 3", "м", "600", "300", today.minusDays(3),
                RiskCalculator.addWorkingDays(today, 4),
                WorkStatus.IN_PROGRESS, foremanId, brigadierId, "Электромонтажники №2"));
        WorkItem testing = workItemRepository.save(work(project, "W-004", "Испытания электрики",
                "Корпус А, этаж 3", "компл.", "1", "0",
                RiskCalculator.addWorkingDays(today, 5), RiskCalculator.addWorkingDays(today, 10),
                WorkStatus.PLANNED, foremanId, brigadierId, "Электромонтажники №2"));
        WorkItem ceiling = workItemRepository.save(work(project, "W-005", "Закрытие потолков",
                "Корпус А, этаж 3", "компл.", "1", "0",
                RiskCalculator.addWorkingDays(today, 11), RiskCalculator.addWorkingDays(today, 17),
                WorkStatus.PLANNED, foremanId, brigadierId, "Отделочники №2"));
        WorkItem ducts = workItemRepository.save(work(project, "W-006", "Монтаж воздуховодов",
                "Корпус Б, этаж 2", "м", "150", "90", today.minusDays(4),
                RiskCalculator.addWorkingDays(today, 4),
                WorkStatus.IN_PROGRESS, foremanId, brigadierId, "Вентиляция №1"));

        addReports(tile, brigadierId, today, List.of("15", "15", "15", "15"));
        addReports(cable, brigadierId, today, List.of("150", "150"));
        addReports(ducts, brigadierId, today, List.of("30", "30", "30"));

        workDependencyRepository.save(WorkDependency.builder()
                .project(project).predecessor(base).successor(tile).lagDays(0).reserveDays(0).build());
        workDependencyRepository.save(WorkDependency.builder()
                .project(project).predecessor(cable).successor(testing).lagDays(0).reserveDays(1).build());
        workDependencyRepository.save(WorkDependency.builder()
                .project(project).predecessor(testing).successor(ceiling).lagDays(0).reserveDays(1).build());

        saveTask(project, preparation, "Подтвердить готовность основания", "Основание принято прорабом.",
                previousWorkingDay(today, 6), previousWorkingDay(today, 6),
                DepartmentTaskStatus.COMPLETED, foremanId, Set.of(tile), null);
        saveTask(project, design, "Согласовать раскладку плитки", "Проверить раскладку и примыкания.",
                previousWorkingDay(today, 2), previousWorkingDay(today, 1),
                DepartmentTaskStatus.COMPLETED, designerId, Set.of(tile), null);
        saveTask(project, supply, "Доставить плитку и клей", "Подтвердить поставку материалов на этаж.",
                today, today, DepartmentTaskStatus.BLOCKED, supplyId, Set.of(tile),
                "Поставка клея задерживается.");
        saveTask(project, design, "Выдать схему электрики", "Выдать согласованную схему трасс.",
                RiskCalculator.addWorkingDays(today, 1), RiskCalculator.addWorkingDays(today, 1),
                DepartmentTaskStatus.IN_PROGRESS, designerId, Set.of(cable), null);
        saveTask(project, supply, "Подтвердить поставку кабеля", "Проверить наличие кабеля и крепежа.",
                previousWorkingDay(today, 1), previousWorkingDay(today, 1),
                DepartmentTaskStatus.COMPLETED, supplyId, Set.of(cable), null);
        saveTask(project, finance, "Согласовать дополнительную поставку",
                "Зафиксировать согласование дополнительных расходов.",
                RiskCalculator.addWorkingDays(today, 3), RiskCalculator.addWorkingDays(today, 3),
                DepartmentTaskStatus.OPEN, financeId, Set.of(cable), null);
    }

    private UUID demoUser(String email, String firstName, String lastName) {
        return userProvisioner.ensureDemoUser(email, firstName, lastName, DEMO_PASSWORD);
    }

    private void addMember(Project project, UUID userId, ProjectRole role, Department department) {
        projectMemberRepository.save(ProjectMember.builder()
                .project(project).userId(userId).role(role).department(department).build());
    }

    private static WorkItem work(Project project, String code, String title, String location, String unit,
                                 String planned, String completed, LocalDate start, LocalDate end,
                                 WorkStatus status, UUID responsible, UUID brigadier, String crew) {
        return WorkItem.builder().project(project).code(code).title(title).location(location).unit(unit)
                .plannedVolume(new BigDecimal(planned)).completedVolume(new BigDecimal(completed))
                .planStartDate(start).planEndDate(end).status(status)
                .responsibleUserId(responsible).brigadierUserId(brigadier).crewName(crew).build();
    }

    private void addReports(WorkItem work, UUID authorId, LocalDate today, List<String> volumes) {
        LocalDate date = today;
        for (int index = volumes.size() - 1; index >= 0; index--) {
            date = previousWorkingDayOrSame(date);
            workReportRepository.save(WorkReport.builder().workItem(work).authorUserId(authorId)
                    .reportDate(date).completedVolume(new BigDecimal(volumes.get(index))).workerCount(3)
                    .downtimeHours(new BigDecimal("2.0")).downtimeReason("Ожидание материалов")
                    .comment("Демонстрационный сменный отчёт.").build());
            date = date.minusDays(1);
        }
    }

    private void saveTask(Project project, Department department, String title, String description,
                          LocalDate dueDate, LocalDate expectedDate, DepartmentTaskStatus status,
                          UUID assignee, Set<WorkItem> works, String blocker) {
        departmentTaskRepository.save(DepartmentTask.builder().project(project).department(department)
                .title(title).description(description).dueDate(dueDate).expectedReadyDate(expectedDate)
                .status(status).assigneeUserId(assignee).workItems(works).blockerReason(blocker).build());
    }

    private static LocalDate previousWorkingDay(LocalDate date, int days) {
        LocalDate result = date;
        int remaining = days;
        while (remaining > 0) {
            result = result.minusDays(1);
            if (result.getDayOfWeek().getValue() <= 5) {
                remaining--;
            }
        }
        return result;
    }

    private static LocalDate previousWorkingDayOrSame(LocalDate date) {
        LocalDate result = date;
        while (result.getDayOfWeek().getValue() > 5) {
            result = result.minusDays(1);
        }
        return result;
    }
}
