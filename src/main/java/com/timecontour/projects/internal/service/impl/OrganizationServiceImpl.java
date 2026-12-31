package com.timecontour.projects.internal.service.impl;

import com.timecontour.identity.api.Person;
import com.timecontour.identity.api.UserDirectory;
import com.timecontour.projects.api.BeforeTransfer;
import com.timecontour.projects.api.BeforeMemberDelete;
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
import com.timecontour.shared.PageResult;
import com.timecontour.shared.Pagination;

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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.timecontour.projects.api.Role.*;
import static com.timecontour.shared.Checks.*;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrganizationServiceImpl implements OrganizationService {
    private static final int MAX_SEARCH_CHARACTERS = 255;

    private final ProjectAccess projectAccess;
    private final ProjectMapper projectMapper;
    private final UserDirectory userDirectory;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final DepartmentRepository departmentRepository;
    private final ProjectMembershipPolicy projectMembershipPolicy;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;
    private final Pagination pagination;

    /**
     * Проверяет, используется ли код проекта.
     */
    public boolean hasCode(String code) {
        return projectRepository.existsByCode(code);
    }

    /**
     * Возвращает страницу доступных пользователю проектов с поиском по коду или названию.
     */
    public PageResult<ProjectView> list(UUID user, String q, Integer page) {
        boolean admin = userDirectory.admin(user);
        Pageable pageable = pagination.request(page, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        require(q == null || q.length() <= MAX_SEARCH_CHARACTERS, "Проверьте поиск.");
        String search = q == null ? "" : q.strip().toLowerCase(Locale.ROOT);
        Page<Project> projects = projectRepository.findVisibleTo(user, admin, search, pageable);
        List<UUID> projectIds = projects.stream().map(Project::getId).toList();
        Map<UUID, ProjectMember> mine = projectMemberRepository.findByUserIdAndProjectIdIn(user, projectIds)
            .stream().collect(Collectors.toMap(ProjectMember::getProjectId, member -> member));
        List<UUID> departmentIds = mine.values().stream().map(ProjectMember::getDepartmentId)
            .filter(Objects::nonNull).distinct().toList();
        Map<UUID, String> units = departmentRepository.findAllById(departmentIds).stream()
            .collect(Collectors.toMap(Department::getId, Department::getName));
        return PageResult.from(projects.map(p -> {
            ProjectMember m = mine.get(p.getId());
            UUID d = m == null ? null : m.getDepartmentId();
            return projectMapper.project(p, m, units.get(d), admin);
        }));
    }

    /**
     * Возвращает данные одного доступного проекта, независимо от его позиции в списке.
     */
    public ProjectView project(UUID user, UUID projectId) {
        Team team = projectAccess.read(projectId, user);
        Project project = projectRepository.findById(projectId).orElseThrow(Checks::missing);
        ProjectMember membership = projectMemberRepository.findByUserIdAndProjectIdIn(user, List.of(projectId))
            .stream().findFirst().orElse(null);
        String departmentName = membership == null || membership.getDepartmentId() == null
            ? null : team.department(membership.getDepartmentId()).name();
        return projectMapper.project(project, membership, departmentName, team.admin());
    }

    /**
     * Создаёт проект с назначенным руководителем; операция доступна системному администратору.
     */
    @Transactional
    public UUID create(UUID user, ProjectCreateRequest input) {
        allow(userDirectory.admin(user));
        require(ZoneId.getAvailableZoneIds().contains(input.timezone()), "Выберите часовой пояс.");
        require(!input.planEndDate().isBefore(input.planStartDate()), "Проверьте даты проекта.");
        Project p = projectRepository.save(Project.builder().name(input.name().strip()).code(input.code().strip())
            .timezone(input.timezone()).planStartDate(input.planStartDate()).planEndDate(input.planEndDate())
            .location(input.location()).description(input.description()).build());
        if (input.managerId() != null) {
            save(user, projectAccess.write(p.getId(), user), null, new MemberAssignmentRequest(input.managerId(), PROJECT_MANAGER, null, null));
        }
        return p.getId();
    }

    /**
     * Загружает проект с правом записи и проверяет полномочия управления.
     */
    private Team manage(UUID id, UUID user) {
        Team team = projectAccess.write(id, user);
        allow(team.admin() || team.manager());
        return team;
    }

    /**
     * Возвращает отделы выбранного проекта.
     */
    public PageResult<TeamDepartment> units(UUID user, UUID id, Integer page) {
        projectAccess.read(id, user);
        return PageResult.from(departmentRepository.findByProjectId(id, pagination.request(page, Sort.by(Sort.Direction.DESC, "createdAt", "id")))
            .map(projectMapper::department));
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
        Team team = manage(id, user);
        team.department(unit);
        conflict(team.members().values().stream().noneMatch(m -> unit.equals(m.departmentId())), "В отделе есть сотрудники.");
        eventPublisher.publishEvent(new BeforeTransfer(id, null, unit));
        departmentRepository.deleteById(unit);
    }

    /**
     * Возвращает отделы проекта, иерархию участников и полномочия управления.
     */
    public OrganizationTree tree(UUID user, UUID id) {
        Team team = projectAccess.read(id, user);
        List<Role> roles = projectMembershipPolicy.roles(team);
        Map<UUID, Person> people = userDirectory.people(team.members().values().stream().map(TeamMember::userId).toList())
            .stream().collect(Collectors.toMap(Person::id, person -> person));
        List<MemberView> nodes = team.members().values().stream().map(member -> {
            Person person = people.get(member.userId());
            String email = !roles.isEmpty() && person != null ? person.email() : null;
            return new MemberView(member.id(), member.userId(), person == null ? "Нет данных" : person.name(),
                member.role(), member.departmentId(), member.supervisorMemberId(),
                projectMembershipPolicy.editable(team, member), email);
        }).sorted(Comparator.comparing(MemberView::name)).toList();
        return new OrganizationTree(nodes, team.departments(), roles, team.admin() || team.manager(), team.admin(),
            team.actor() == null ? null : team.actor().id(), pagination.pageSize());
    }

    /**
     * Возвращает страницу результатов поиска пользователей с ограниченным размером.
     */
    private PageResult<Person> search(String q, Integer page) {
        require(q == null || q.length() <= MAX_SEARCH_CHARACTERS, "Проверьте поиск.");
        return userDirectory.search(q == null ? "" : q, page == null ? 0 : page);
    }

    /**
     * Выполняет поиск пользователей для уполномоченных администраторов.
     */
    public PageResult<Person> directory(UUID user, String q, Integer page) {
        allow(userDirectory.admin(user));
        return search(q, page);
    }

    /**
     * Возвращает страницу кандидатов для участия в проекте с отметкой уже назначенных пользователей.
     */
    public PageResult<CandidateView> candidates(UUID user, UUID id, String q, Integer page) {
        Team team = projectAccess.read(id, user);
        allow(!projectMembershipPolicy.roles(team).isEmpty());
        Set<UUID> ids = team.members().values().stream().map(TeamMember::userId).collect(Collectors.toSet());
        return search(q, page).map(person -> new CandidateView(person, ids.contains(person.id())));
    }

    /**
     * Возвращает допустимых руководителей для выбранного отдела и роли.
     */
    public List<UUID> supervisors(UUID user, UUID id, Role role, UUID departmentId) {
        require(role != null, "Выберите должность.");
        return projectMembershipPolicy.supervisors(projectAccess.read(id, user), role, departmentId).stream().map(TeamMember::id).toList();
    }

    /**
     * Добавляет участника в проект с проверкой допустимой роли, отдела и руководителя.
     */
    @Transactional
    public UUID assign(UUID user, UUID id, MemberAssignmentRequest input) {
        return save(user, projectAccess.write(id, user), null, input);
    }

    /**
     * Изменяет назначение участника проекта после проверки полномочий, роли, отдела и зависимых назначений.
     */
    @Transactional
    public void change(UUID user, UUID id, UUID memberId, MemberAssignmentRequest input) {
        save(user, projectAccess.write(id, user), memberId, input);
    }

    /**
     * Создаёт или изменяет участие в проекте под блокировкой проекта, проверяет иерархию назначений и связанные задачи.
     */
    private UUID save(UUID user, Team team, UUID memberId, MemberAssignmentRequest input) {
        TeamMember old = memberId == null ? null : team.member(memberId);
        if (old != null) {
            allow(projectMembershipPolicy.editable(team, old) && old.userId().equals(input.userId()));
            allow(old.role() != PROJECT_MANAGER || input.role() == PROJECT_MANAGER);
        }
        projectMembershipPolicy.validate(team, input.userId(), input.role(), input.departmentId(), input.supervisorMemberId());
        require(userDirectory.exists(input.userId()), "Аккаунт не найден.");
        if (old == null) {
            conflict(!projectMemberRepository.existsByProjectIdAndUserId(team.projectId(), input.userId()), "Участник уже в проекте.");
        } else {
            if (old.role() == input.role() && Objects.equals(old.departmentId(), input.departmentId())
                && Objects.equals(old.supervisorMemberId(), input.supervisorMemberId())) {
                return memberId;
            }
            if (old.role() != input.role() || !Objects.equals(old.departmentId(), input.departmentId())) {
                detachable(team, memberId);
            }
        }
        if (input.role() == PROJECT_MANAGER) {
            conflict(team.members().values().stream().noneMatch(m -> m.role() == PROJECT_MANAGER),
                "Используйте замену руководителя.");
        }
        ProjectMember projectMember = old == null ? new ProjectMember(team.projectId(), input.userId()) : projectMemberRepository.findById(memberId).orElseThrow();
        projectMember.assign(input.role(), input.departmentId(), input.supervisorMemberId());
        projectMemberRepository.save(projectMember);
        changed(user, old, projectMember);
        return projectMember.getId();
    }

    /**
     * Публикует уведомления после изменения состава участников проекта.
     */
    private void changed(UUID actor, TeamMember old, ProjectMember projectMember) {
        log.info("membership actor={} project={} before={} after={}", actor, projectMember.getProjectId(), old, projectMapper.member(projectMember));
        eventPublisher.publishEvent(new ProjectMemberAssigned(UUID.randomUUID(), projectMember.getProjectId(), projectMember.getId(),
            projectMember.getUserId(), clock.instant()));
    }

    /**
     * Заменяет руководителя проекта и сохраняет допустимые связи подчинённости.
     */
    @Transactional
    public void replace(UUID user, UUID id, MemberAssignmentRequest input) {
        Team team = projectAccess.write(id, user);
        allow(team.admin());
        require(input.role() == PROJECT_MANAGER, "Выберите руководителя проекта.");
        TeamMember prev = team.members().values().stream().filter(m -> m.role() == PROJECT_MANAGER).findFirst().orElseThrow(Checks::missing);
        if (prev.userId().equals(input.userId())) {
            return;
        }
        TeamMember existing = team.members().values().stream().filter(m -> m.userId().equals(input.userId())).findFirst().orElse(null);
        if (existing != null) {
            detachable(team, existing.id());
        }
        projectMembershipPolicy.validate(team, input.userId(), input.role(), input.departmentId(), input.supervisorMemberId());
        require(userDirectory.exists(input.userId()), "Аккаунт не найден.");
        ProjectMember next = existing == null ? new ProjectMember(id, input.userId()) : projectMemberRepository.findById(existing.id()).orElseThrow();
        List<ProjectMember> children = projectMemberRepository.findByProjectId(id).stream().filter(m -> prev.id().equals(m.getSupervisorMemberId())).toList();
        // Временно отвязываем непосредственных подчинённых в пределах транзакции, чтобы не нарушить уникальность руководителя проекта.
        for (ProjectMember child : children) {
            child.assign(child.getRole(), child.getDepartmentId(), null);
        }
        projectMemberRepository.flush();
        eventPublisher.publishEvent(new BeforeMemberDelete(id, prev.id()));
        projectMemberRepository.deleteById(prev.id());
        projectMemberRepository.flush();
        next.assign(PROJECT_MANAGER, null, null);
        projectMemberRepository.save(next);
        changed(user, prev, next);
        for (ProjectMember child : children) {
            child.assign(child.getRole(), child.getDepartmentId(), next.getId());
            changed(user, team.member(child.getId()), child);
        }
    }

    /**
     * Проверяет отсутствие зависимых назначений, препятствующих удалению участника.
     */
    private void detachable(Team team, UUID memberId) {
        conflict(team.members().values().stream().noneMatch(m -> memberId.equals(m.supervisorMemberId())),
            "Сначала переназначьте подчинённых.");
        eventPublisher.publishEvent(new BeforeTransfer(team.projectId(), memberId, null));
    }

    /**
     * Удаляет участника из проекта, если его назначение не связано с зависимыми данными.
     */
    @Transactional
    public void remove(UUID user, UUID id, UUID memberId) {
        Team team = projectAccess.write(id, user);
        TeamMember old = team.member(memberId);
        allow(projectMembershipPolicy.editable(team, old));
        detachable(team, memberId);
        eventPublisher.publishEvent(new BeforeMemberDelete(id, memberId));
        projectMemberRepository.deleteById(memberId);
        log.info("membership removed actor={} project={} before={}", user, id, old);
    }
}
