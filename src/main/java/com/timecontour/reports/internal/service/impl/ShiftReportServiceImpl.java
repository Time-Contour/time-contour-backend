package com.timecontour.reports.internal.service.impl;

import com.timecontour.identity.api.Person;
import com.timecontour.identity.api.UserDirectory;
import com.timecontour.projects.api.BeforeMemberDelete;
import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.projects.api.Team;
import com.timecontour.projects.api.dto.TeamMember;
import com.timecontour.reports.internal.dto.*;
import com.timecontour.reports.internal.entity.ShiftReport;
import com.timecontour.reports.internal.entity.ShiftReportTask;
import com.timecontour.reports.internal.repository.ShiftReportRepository;
import com.timecontour.reports.internal.repository.ShiftReportTaskRepository;
import com.timecontour.reports.internal.service.ShiftReportService;
import com.timecontour.shared.Checks;
import com.timecontour.shared.PageResult;
import com.timecontour.shared.Pagination;
import com.timecontour.tasks.api.TaskFacade;
import com.timecontour.tasks.api.BeforeTaskDelete;
import com.timecontour.tasks.api.dto.TaskLink;

import java.time.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.timecontour.projects.api.Role.*;
import static com.timecontour.shared.Checks.*;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ShiftReportServiceImpl implements ShiftReportService {
    private final ProjectAccess projectAccess;

    private final TaskFacade taskFacade;

    private final UserDirectory userDirectory;

    private final ShiftReportRepository shiftReportRepository;

    private final ShiftReportTaskRepository shiftReportTaskRepository;

    private final Pagination pagination;

    private final Clock clock;

    /**
     * Руководитель видит собственные отчёты и отчёты руководителей отделов, остальные — свои.
     */
    private boolean visible(Team team, TeamMember author) {
        return team.actor() != null && author != null && (team.actor().id().equals(author.id())
            || team.manager() && (author.role() == DEPARTMENT_HEAD || author.role() == FOREMAN));
    }

    /**
     * Возвращает страницу отчётов после проверки доступа на уровне SQL.
     */
    public PageResult<ShiftReportView> list(UUID userId, UUID projectId, Integer page) {
        Team team = projectAccess.read(projectId, userId);
        List<UUID> authors = team.members().values().stream().filter(member -> visible(team, member))
            .map(TeamMember::id).toList();
        if (authors.isEmpty()) {
            return new PageResult<>(List.of(), 0);
        }
        Page<ShiftReport> reports = shiftReportRepository.findByProjectIdAndAuthorMemberIdIn(projectId, authors,
            pagination.request(page, Sort.by(Sort.Direction.DESC, "createdAt", "id")));
        Map<UUID, Person> people = userDirectory.people(reports.stream()
                .map(report -> team.member(report.getAuthorMemberId()).userId()).distinct().toList())
            .stream().collect(Collectors.toMap(Person::id, Function.identity()));
        return PageResult.from(reports).map(report -> view(team, report, people));
    }

    /**
     * Возвращает отчёт и ссылки на задачи, не раскрывая недоступные пользователю задачи.
     */
    public ShiftReportDetail detail(UUID userId, UUID projectId, UUID reportId) {
        Team team = projectAccess.read(projectId, userId);
        ShiftReport report = find(projectId, reportId);
        allow(visible(team, team.members().get(report.getAuthorMemberId())));
        UUID authorUserId = team.member(report.getAuthorMemberId()).userId();
        Map<UUID, Person> people = userDirectory.people(List.of(authorUserId)).stream()
            .collect(Collectors.toMap(Person::id, Function.identity()));
        List<TaskLink> tasks = taskFacade.links(team, taskIds(reportId)).stream().filter(TaskLink::readable).toList();
        return new ShiftReportDetail(view(team, report, people), tasks);
    }

    /**
     * Создаёт не более одного отчёта автора на календарную дату проекта.
     */
    @Transactional
    public UUID create(UUID userId, UUID projectId, ShiftReportRequest request) {
        Team team = projectAccess.write(projectId, userId);
        allow(team.actor() != null);
        UUID authorMemberId = team.actor().id();
        require(!request.reportDate().isAfter(LocalDate.now(clock.withZone(ZoneId.of(team.timezone())))),
            "Дата отчёта не может быть в будущем.");
        conflict(!shiftReportRepository.existsByAuthorMemberIdAndReportDate(authorMemberId, request.reportDate()),
            "Отчёт за эту смену уже создан.");
        verifyTasks(team, request.taskIds());
        ShiftReport report = shiftReportRepository.save(new ShiftReport(projectId, authorMemberId,
            request.reportDate(), request.description().strip(), clock.instant()));
        replaceTasks(report, request.taskIds());
        return report.getId();
    }

    /**
     * Автор может изменять содержимое отчёта; дата смены остаётся неизменной.
     */
    @Transactional
    public void update(UUID userId, UUID projectId, UUID reportId, ShiftReportRequest request) {
        Team team = projectAccess.write(projectId, userId);
        ShiftReport report = find(projectId, reportId);
        allow(team.actor() != null && team.actor().id().equals(report.getAuthorMemberId()));
        conflict(request.version() != null && request.version() == report.getVersion(), "Отчёт изменился. Обновите данные.");
        require(report.getReportDate().equals(request.reportDate()), "Дата смены не изменяется.");
        verifyTasks(team, request.taskIds());
        boolean tasksChanged = !new HashSet<>(taskIds(reportId)).equals(request.taskIds());
        report.edit(request.description().strip(), tasksChanged, clock.instant());
        if (tasksChanged) {
            replaceTasks(report, request.taskIds());
        }
    }

    /**
     * Защищает авторство отчёта от удаления участника вместе с его историей.
     */
    @EventListener
    public void beforeMemberDelete(BeforeMemberDelete event) {
        if (event.memberId() != null) {
            conflict(!shiftReportRepository.existsByAuthorMemberId(event.memberId()),
                "У участника есть сменные отчёты. Сохраните его в составе проекта.");
        }
    }

    /**
     * Не удаляет задачу, включённую в сменный отчёт.
     */
    @EventListener
    public void beforeTaskDelete(BeforeTaskDelete event) {
        conflict(!shiftReportTaskRepository.existsByTaskId(event.taskId()), "Задача включена в сменный отчёт.");
    }

    /**
     * Загружает отчёт указанного проекта или возвращает ошибку отсутствующего ресурса.
     */
    private ShiftReport find(UUID projectId, UUID reportId) {
        return shiftReportRepository.findByProjectIdAndId(projectId, reportId).orElseThrow(Checks::missing);
    }

    /**
     * Возвращает идентификаторы всех задач, включённых в сменный отчёт.
     */
    private List<UUID> taskIds(UUID reportId) {
        return shiftReportTaskRepository.findByShiftReportIdOrderByTaskId(reportId).stream()
            .map(ShiftReportTask::getTaskId).toList();
    }

    /**
     * Проверяет принадлежность всех выбранных задач проекту и право автора на их чтение.
     */
    private void verifyTasks(Team team, Set<UUID> taskIds) {
        List<TaskLink> tasks = taskFacade.links(team, taskIds);
        allow(tasks.size() == taskIds.size() && tasks.stream().allMatch(TaskLink::readable));
    }

    /**
     * Синхронизирует связи отчёта: удаляет исключённые задачи и добавляет только новые.
     */
    private void replaceTasks(ShiftReport report, Set<UUID> taskIds) {
        List<ShiftReportTask> existing = shiftReportTaskRepository.findByShiftReportIdOrderByTaskId(report.getId());
        Set<UUID> existingIds = existing.stream().map(ShiftReportTask::getTaskId).collect(Collectors.toSet());
        shiftReportTaskRepository.deleteAll(existing.stream().filter(link -> !taskIds.contains(link.getTaskId())).toList());
        shiftReportTaskRepository.saveAll(taskIds.stream().filter(taskId -> !existingIds.contains(taskId))
            .map(taskId -> new ShiftReportTask(report.getProjectId(), report.getId(), taskId)).toList());
    }

    /**
     * Формирует DTO отчёта с именем автора, состоянием анализа и признаком права редактирования.
     */
    private ShiftReportView view(Team team, ShiftReport report, Map<UUID, Person> people) {
        Person author = people.get(team.member(report.getAuthorMemberId()).userId());
        return new ShiftReportView(report.getId(), report.getAuthorMemberId(), author == null ? "Участник" : author.name(),
            report.getReportDate(), report.getDescription(), report.getCreatedAt(), report.getUpdatedAt(),
            report.getAiStatus(), report.getAiAnalyzedAt(), report.getVersion(),
            team.actor() != null && team.actor().id().equals(report.getAuthorMemberId()));
    }
}
