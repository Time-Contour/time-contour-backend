package com.timecontour.projects.internal.service;

import com.timecontour.projects.api.*;
import com.timecontour.projects.internal.mapper.ProjectMapper;
import com.timecontour.projects.internal.entity.*;
import com.timecontour.projects.internal.repository.*;
import com.timecontour.projects.internal.dto.Organization.*;
import com.timecontour.identity.api.*;
import com.timecontour.shared.Checks;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import static com.timecontour.projects.api.Role.*;
import static com.timecontour.shared.Checks.*;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly=true)
public class OrganizationService {
    private final ProjectAccess access;
    private final UserDirectory users;
    private final Projects projects;
    private final Members members;
    private final Departments departments;
    private final ProjectMembershipPolicy policy;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public boolean hasCode(String code) { return projects.existsByCode(code); }

    public List<ProjectView> list(UUID user) {
        boolean admin = users.admin(user);
        var mine = members.findByUserId(user).stream().collect(Collectors.toMap(ProjectMember::getProjectId,m -> m));
        var departmentIds = mine.values().stream().map(ProjectMember::getDepartmentId)
                .filter(Objects::nonNull).distinct().toList();
        var units = departments.findAllById(departmentIds).stream()
                .collect(Collectors.toMap(Department::getId,Department::getName));
        var rows = admin ? projects.findAll() : projects.findAllById(mine.keySet());
        return rows.stream().sorted(Comparator.comparing(Project::getName)).map(p -> {
            var m = mine.get(p.getId());
            UUID d = m == null ? null : m.getDepartmentId();
            return ProjectMapper.project(p, m, units.get(d), admin);
        }).toList();
    }

    @Transactional
    public UUID create(UUID user, Create input) {
        allow(users.admin(user));
        require(ZoneId.getAvailableZoneIds().contains(input.timezone()), "Выберите часовой пояс.");
        require(!input.planEndDate().isBefore(input.planStartDate()), "Проверьте даты проекта.");
        var p = projects.save(Project.builder().name(input.name().strip()).code(input.code().strip())
                .timezone(input.timezone()).planStartDate(input.planStartDate()).planEndDate(input.planEndDate())
                .location(input.location()).description(input.description()).build());
        if (input.managerId() != null) {
            save(user,access.write(p.getId(),user),null,new Assignment(input.managerId(),PROJECT_MANAGER,null,null));
        }
        return p.getId();
    }

    private Team manage(UUID id, UUID user) {
        var t = access.write(id,user);
        allow(t.admin() || t.manager());
        return t;
    }

    public List<Team.Department> units(UUID user, UUID id) {
        return access.read(id,user).departments();
    }

    @Transactional
    public UUID addUnit(UUID user, UUID id, Unit input) {
        manage(id,user);
        return departments.save(new Department(id,input.code().strip(),input.name().strip(),input.kind())).getId();
    }

    @Transactional
    public void rename(UUID user, UUID id, UUID unit, Unit input) {
        var d = manage(id,user).department(unit);
        require(d.kind().equals(input.kind()),"Нельзя изменить тип отдела.");
        departments.findById(d.id()).orElseThrow(Checks::missing).rename(input.code().strip(),input.name().strip());
    }

    @Transactional
    public void removeUnit(UUID user, UUID id, UUID unit) {
        Team t = manage(id,user);
        t.department(unit);
        conflict(t.members().values().stream().noneMatch(m -> unit.equals(m.departmentId())), "В отделе есть сотрудники.");
        events.publishEvent(new BeforeTransfer(id,null,unit));
        departments.deleteById(unit);
    }

    public Tree tree(UUID user, UUID id) {
        var t = access.read(id,user);
        var names = users.people(t.members().values().stream().map(Team.Member::userId).toList())
                .stream().collect(Collectors.toMap(Person::id,Person::name));
        var nodes = t.members().values().stream().map(m -> new Node(m.id(),m.userId(),
                names.getOrDefault(m.userId(),"Нет данных"),m.role(),m.departmentId(),m.supervisorMemberId(),
                policy.editable(t,m))).sorted(Comparator.comparing(Node::name)).toList();
        return new Tree(nodes,t.departments(),policy.roles(t),t.admin() || t.manager(),t.admin(),
                t.actor() == null ? null : t.actor().id());
    }

    private List<Person> search(String q, Integer page) {
        require((q == null || q.length() <= 255) && (page == null || page >= 0 && page < 100000), "Проверьте поиск.");
        return users.search(q == null ? "" : q, page == null ? 0 : page);
    }

    public List<Person> directory(UUID user, String q, Integer page) {
        allow(users.admin(user));
        return search(q,page);
    }

    public List<Candidate> candidates(UUID user, UUID id, String q, Integer page) {
        var t = access.read(id,user);
        allow(!policy.roles(t).isEmpty());
        var ids = t.members().values().stream().map(Team.Member::userId).collect(Collectors.toSet());
        return search(q,page).stream().map(p -> new Candidate(p,ids.contains(p.id()))).toList();
    }

    public List<UUID> supervisors(UUID user, UUID id, Role role, UUID departmentId) {
        require(role != null,"Выберите должность.");
        return policy.supervisors(access.read(id,user),role,departmentId).stream().map(Team.Member::id).toList();
    }

    @Transactional
    public UUID assign(UUID user, UUID id, Assignment input) {
        return save(user,access.write(id,user),null,input);
    }

    @Transactional
    public void change(UUID user, UUID id, UUID member, Assignment input) {
        save(user,access.write(id,user),member,input);
    }

    private UUID save(UUID user, Team t, UUID member, Assignment input) {
        var old = member == null ? null : t.member(member);
        if (old != null) {
            allow(policy.editable(t,old) && old.userId().equals(input.userId()));
            allow(old.role()!=PROJECT_MANAGER || input.role()==PROJECT_MANAGER);
        }
        policy.validate(t,input.userId(),input.role(),input.departmentId(),input.supervisorMemberId());
        require(users.exists(input.userId()),"Аккаунт не найден.");
        if (old == null) {
            conflict(!members.existsByProjectIdAndUserId(t.projectId(),input.userId()), "Участник уже в проекте.");
        } else {
            if (old.role() == input.role() && Objects.equals(old.departmentId(),input.departmentId())
                    && Objects.equals(old.supervisorMemberId(),input.supervisorMemberId())) return member;
            if (old.role()!=input.role() || !Objects.equals(old.departmentId(),input.departmentId())) {
                detachable(t,member);
            }
        }
        if (input.role()==PROJECT_MANAGER) {
            conflict(t.members().values().stream().noneMatch(m -> m.role()==PROJECT_MANAGER),
                    "Используйте замену руководителя.");
        }
        var row = old == null ? new ProjectMember(t.projectId(),input.userId()) : members.findById(member).orElseThrow();
        row.assign(input.role(),input.departmentId(),input.supervisorMemberId());
        members.save(row);
        changed(user,old,row);
        return row.getId();
    }

    private void changed(UUID actor, Team.Member old, ProjectMember row) {
        log.info("membership actor={} project={} before={} after={}",actor,row.getProjectId(),old,ProjectMapper.member(row));
        events.publishEvent(new ProjectMemberAssigned(UUID.randomUUID(),row.getProjectId(),row.getId(),
                row.getUserId(),clock.instant()));
    }

    @Transactional
    public void replace(UUID user, UUID id, Assignment input) {
        Team t = access.write(id,user);
        allow(t.admin());
        require(input.role()==PROJECT_MANAGER, "Выберите руководителя проекта.");
        var prev = t.members().values().stream().filter(m -> m.role()==PROJECT_MANAGER).findFirst().orElseThrow(Checks::missing);
        if (prev.userId().equals(input.userId())) return;
        var existing = t.members().values().stream().filter(m -> m.userId().equals(input.userId())).findFirst().orElse(null);
        if (existing != null) detachable(t,existing.id());
        policy.validate(t,input.userId(),input.role(),input.departmentId(),input.supervisorMemberId());
        require(users.exists(input.userId()),"Аккаунт не найден.");
        var next = existing == null ? new ProjectMember(id,input.userId()) : members.findById(existing.id()).orElseThrow();
        var children = members.findByProjectId(id).stream().filter(m -> prev.id().equals(m.getSupervisorMemberId())).toList();
        // Detach direct reports only inside this transaction to satisfy the unique manager index.
        for (var child : children) child.assign(child.getRole(),child.getDepartmentId(),null);
        members.flush();
        members.deleteById(prev.id());
        members.flush();
        next.assign(PROJECT_MANAGER,null,null);
        members.save(next);
        changed(user,prev,next);
        for (var child : children) {
            child.assign(child.getRole(),child.getDepartmentId(),next.getId());
            changed(user,t.member(child.getId()),child);
        }
    }

    private void detachable(Team t, UUID member) {
        conflict(t.members().values().stream().noneMatch(m -> member.equals(m.supervisorMemberId())),
                "Сначала переназначьте подчинённых.");
        events.publishEvent(new BeforeTransfer(t.projectId(),member,null));
    }

    @Transactional
    public void remove(UUID user, UUID id, UUID member) {
        var t = access.write(id,user);
        var old = t.member(member);
        allow(policy.editable(t,old));
        detachable(t,member);
        members.deleteById(member);
        log.info("membership removed actor={} project={} before={}",user,id,old);
    }
}
