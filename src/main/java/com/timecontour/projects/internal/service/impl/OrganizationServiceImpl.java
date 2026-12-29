package com.timecontour.projects.internal.service.impl;

import com.timecontour.identity.api.Person;
import com.timecontour.identity.api.UserDirectory;
import com.timecontour.projects.api.BeforeTransfer;
import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.projects.api.ProjectMemberAssigned;
import com.timecontour.projects.api.Role;
import com.timecontour.projects.api.Team;
import com.timecontour.projects.api.dto.TeamDepartment;
import com.timecontour.projects.api.dto.TeamMember;
import com.timecontour.projects.internal.dto.CandidateView;
import com.timecontour.projects.internal.dto.DepartmentRequest;
import com.timecontour.projects.internal.dto.MemberAssignmentRequest;
import com.timecontour.projects.internal.dto.MemberView;
import com.timecontour.projects.internal.dto.OrganizationTree;
import com.timecontour.projects.internal.dto.ProjectCreateRequest;
import com.timecontour.projects.internal.dto.ProjectView;
import com.timecontour.projects.internal.entity.Department;
import com.timecontour.projects.internal.entity.Project;
import com.timecontour.projects.internal.entity.ProjectMember;
import com.timecontour.projects.internal.mapper.ProjectMapper;
import com.timecontour.projects.internal.repository.DepartmentRepository;
import com.timecontour.projects.internal.repository.ProjectMemberRepository;
import com.timecontour.projects.internal.repository.ProjectRepository;
import com.timecontour.projects.internal.service.OrganizationService;
import com.timecontour.shared.Checks;
import java.time.*;
import java.util.*;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.timecontour.projects.api.Role.*;
import static com.timecontour.shared.Checks.*;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrganizationServiceImpl implements OrganizationService {
    private final ProjectAccess access;
    private final UserDirectory users;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final DepartmentRepository departmentRepository;
    private final ProjectMembershipPolicy policy;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    /**
     * Проверяет, используется ли код проекта.
     */
    public boolean hasCode(String code) {
        return projectRepository.existsByCode(code);
    }

    /**
     * Возвращает ресурсы, доступные текущему пользователю.
     */
    public List<ProjectView> list(UUID user) {
        boolean admin = users.admin(user);
        Map<UUID, ProjectMember> mine = projectMemberRepository.findByUserId(user).stream().collect(Collectors.toMap(ProjectMember::getProjectId, m -> m));
        List<UUID> departmentIds = mine.values().stream().map(ProjectMember::getDepartmentId)
            .filter(Objects::nonNull).distinct().toList();
        Map<UUID, String> units = departmentRepository.findAllById(departmentIds).stream()
            .collect(Collectors.toMap(Department::getId, Department::getName));
        List<Project> rows = admin ? projectRepository.findAll() : projectRepository.findAllById(mine.keySet());
        return rows.stream().sorted(Comparator.comparing(Project::getName)).map(p -> {
            ProjectMember m = mine.get(p.getId());
            UUID d = m == null ? null : m.getDepartmentId();
            return ProjectMapper.project(p, m, units.get(d), admin);
        }).toList();
    }

    /**
     * Создаёт запрошенный ресурс после проверки данных и полномочий.
     */
    @Transactional
    public UUID create(UUID user, ProjectCreateRequest input) {
        allow(users.admin(user));
        require(ZoneId.getAvailableZoneIds().contains(input.timezone()), "Выберите часовой пояс.");
        require(!input.planEndDate().isBefore(input.planStartDate()), "Проверьте даты проекта.");
        Project p = projectRepository.save(Project.builder().name(input.name().strip()).code(input.code().strip())
            .timezone(input.timezone()).planStartDate(input.planStartDate()).planEndDate(input.planEndDate())
            .location(input.location()).description(input.description()).build());
        if (input.managerId() != null) {
            save(user, access.write(p.getId(), user), null, new MemberAssignmentRequest(input.managerId(), PROJECT_MANAGER, null, null));
        }
        return p.getId();
    }

    /**
     * Загружает проект с правом записи и проверяет полномочия управления.
     */
    private Team manage(UUID id, UUID user) {
        Team t = access.write(id, user);
        allow(t.admin() || t.manager());
        return t;
    }

    /**
     * Возвращает отделы выбранного проекта.
     */
    public List<TeamDepartment> units(UUID user, UUID id) {
        return access.read(id, user).departments();
    }

    /**
     * Создаёт отдел после проверки полномочий управления проектом.
     */
    @Transactional
    public UUID addUnit(UUID user, UUID id, DepartmentRequest input) {
        manage(id, user);
        return departmentRepository.save(new Department(id, input.code().strip(), input.name().strip(), input.kind())).getId();
    }

    /**
     * Обновляет редактируемые поля отдела.
     */
    @Transactional
    public void rename(UUID user, UUID id, UUID unit, DepartmentRequest input) {
        TeamDepartment d = manage(id, user).department(unit);
        require(d.kind().equals(input.kind()), "Нельзя изменить тип отдела.");
        departmentRepository.findById(d.id()).orElseThrow(Checks::missing).rename(input.code().strip(), input.name().strip());
    }

    /**
     * Удаляет отдел только при отсутствии зависимых назначений.
     */
    @Transactional
    public void removeUnit(UUID user, UUID id, UUID unit) {
        Team t = manage(id, user);
        t.department(unit);
        conflict(t.members().values().stream().noneMatch(m -> unit.equals(m.departmentId())), "В отделе есть сотрудники.");
        events.publishEvent(new BeforeTransfer(id, null, unit));
        departmentRepository.deleteById(unit);
    }

    /**
     * Возвращает отделы проекта, иерархию участников и полномочия управления.
     */
    public OrganizationTree tree(UUID user, UUID id) {
        Team t = access.read(id, user);
        Map<UUID, String> names = users.people(t.members().values().stream().map(TeamMember::userId).toList())
            .stream().collect(Collectors.toMap(Person::id, Person::name));
        List<MemberView> nodes = t.members().values().stream().map(m -> new MemberView(m.id(), m.userId(),
            names.getOrDefault(m.userId(), "Нет данных"), m.role(), m.departmentId(), m.supervisorMemberId(),
            policy.editable(t, m))).sorted(Comparator.comparing(MemberView::name)).toList();
        return new OrganizationTree(nodes, t.departments(), policy.roles(t), t.admin() || t.manager(), t.admin(),
            t.actor() == null ? null : t.actor().id());
    }

    /**
     * Возвращает страницу результатов поиска пользователей с ограниченным размером.
     */
    private List<Person> search(String q, Integer page) {
        require((q == null || q.length() <= 255) && (page == null || page >= 0 && page < 100000), "Проверьте поиск.");
        return users.search(q == null ? "" : q, page == null ? 0 : page);
    }

    /**
     * Выполняет поиск пользователей для уполномоченных администраторов.
     */
    public List<Person> directory(UUID user, String q, Integer page) {
        allow(users.admin(user));
        return search(q, page);
    }

    /**
     * Возвращает подходящих кандидатов с учётом заданных фильтров.
     */
    public List<CandidateView> candidates(UUID user, UUID id, String q, Integer page) {
        Team t = access.read(id, user);
        allow(!policy.roles(t).isEmpty());
        Set<UUID> ids = t.members().values().stream().map(TeamMember::userId).collect(Collectors.toSet());
        return search(q, page).stream().map(p -> new CandidateView(p, ids.contains(p.id()))).toList();
    }

    /**
     * Возвращает допустимых руководителей для выбранного отдела и роли.
     */
    public List<UUID> supervisors(UUID user, UUID id, Role role, UUID departmentId) {
        require(role != null, "Выберите должность.");
        return policy.supervisors(access.read(id, user), role, departmentId).stream().map(TeamMember::id).toList();
    }

    /**
     * Назначает участника или исполнителя на указанный ресурс проекта с проверкой полномочий.
     */
    @Transactional
    public UUID assign(UUID user, UUID id, MemberAssignmentRequest input) {
        return save(user, access.write(id, user), null, input);
    }

    /**
     * Применяет запрошенное изменение после проверки полномочий и текущего состояния.
     */
    @Transactional
    public void change(UUID user, UUID id, UUID member, MemberAssignmentRequest input) {
        save(user, access.write(id, user), member, input);
    }

    /**
     * Сохраняет проверенный ресурс в текущей транзакции.
     */
    private UUID save(UUID user, Team t, UUID member, MemberAssignmentRequest input) {
        TeamMember old = member == null ? null : t.member(member);
        if (old != null) {
            allow(policy.editable(t, old) && old.userId().equals(input.userId()));
            allow(old.role() != PROJECT_MANAGER || input.role() == PROJECT_MANAGER);
        }
        policy.validate(t, input.userId(), input.role(), input.departmentId(), input.supervisorMemberId());
        require(users.exists(input.userId()), "Аккаунт не найден.");
        if (old == null) {
            conflict(!projectMemberRepository.existsByProjectIdAndUserId(t.projectId(), input.userId()), "Участник уже в проекте.");
        } else {
            if (old.role() == input.role() && Objects.equals(old.departmentId(), input.departmentId())
                && Objects.equals(old.supervisorMemberId(), input.supervisorMemberId())) {
                return member;
            }
            if (old.role() != input.role() || !Objects.equals(old.departmentId(), input.departmentId())) {
                detachable(t, member);
            }
        }
        if (input.role() == PROJECT_MANAGER) {
            conflict(t.members().values().stream().noneMatch(m -> m.role() == PROJECT_MANAGER),
                "Используйте замену руководителя.");
        }
        ProjectMember row = old == null ? new ProjectMember(t.projectId(), input.userId()) : projectMemberRepository.findById(member).orElseThrow();
        row.assign(input.role(), input.departmentId(), input.supervisorMemberId());
        projectMemberRepository.save(row);
        changed(user, old, row);
        return row.getId();
    }

    /**
     * Публикует уведомления после изменения состава участников проекта.
     */
    private void changed(UUID actor, TeamMember old, ProjectMember row) {
        log.info("membership actor={} project={} before={} after={}", actor, row.getProjectId(), old, ProjectMapper.member(row));
        events.publishEvent(new ProjectMemberAssigned(UUID.randomUUID(), row.getProjectId(), row.getId(),
            row.getUserId(), clock.instant()));
    }

    /**
     * Заменяет руководителя проекта и сохраняет допустимые связи подчинённости.
     */
    @Transactional
    public void replace(UUID user, UUID id, MemberAssignmentRequest input) {
        Team t = access.write(id, user);
        allow(t.admin());
        require(input.role() == PROJECT_MANAGER, "Выберите руководителя проекта.");
        TeamMember prev = t.members().values().stream().filter(m -> m.role() == PROJECT_MANAGER).findFirst().orElseThrow(Checks::missing);
        if (prev.userId().equals(input.userId())) {
            return;
        }
        TeamMember existing = t.members().values().stream().filter(m -> m.userId().equals(input.userId())).findFirst().orElse(null);
        if (existing != null) {
            detachable(t, existing.id());
        }
        policy.validate(t, input.userId(), input.role(), input.departmentId(), input.supervisorMemberId());
        require(users.exists(input.userId()), "Аккаунт не найден.");
        ProjectMember next = existing == null ? new ProjectMember(id, input.userId()) : projectMemberRepository.findById(existing.id()).orElseThrow();
        List<ProjectMember> children = projectMemberRepository.findByProjectId(id).stream().filter(m -> prev.id().equals(m.getSupervisorMemberId())).toList();
        // Временно отвязываем непосредственных подчинённых в пределах транзакции, чтобы не нарушить уникальность руководителя проекта.
        for (ProjectMember child : children) {
            child.assign(child.getRole(), child.getDepartmentId(), null);
        }
        projectMemberRepository.flush();
        projectMemberRepository.deleteById(prev.id());
        projectMemberRepository.flush();
        next.assign(PROJECT_MANAGER, null, null);
        projectMemberRepository.save(next);
        changed(user, prev, next);
        for (ProjectMember child : children) {
            child.assign(child.getRole(), child.getDepartmentId(), next.getId());
            changed(user, t.member(child.getId()), child);
        }
    }

    /**
     * Проверяет отсутствие зависимых назначений, препятствующих удалению участника.
     */
    private void detachable(Team t, UUID member) {
        conflict(t.members().values().stream().noneMatch(m -> member.equals(m.supervisorMemberId())),
            "Сначала переназначьте подчинённых.");
        events.publishEvent(new BeforeTransfer(t.projectId(), member, null));
    }

    /**
     * Удаляет участника или ресурс проекта после проверки полномочий.
     */
    @Transactional
    public void remove(UUID user, UUID id, UUID member) {
        Team t = access.write(id, user);
        TeamMember old = t.member(member);
        allow(policy.editable(t, old));
        detachable(t, member);
        projectMemberRepository.deleteById(member);
        log.info("membership removed actor={} project={} before={}", user, id, old);
    }
}
