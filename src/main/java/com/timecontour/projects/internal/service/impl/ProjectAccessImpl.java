package com.timecontour.projects.internal.service.impl;

import com.timecontour.identity.api.UserDirectory;
import com.timecontour.projects.api.ProjectAccess;
import com.timecontour.projects.api.Team;
import com.timecontour.projects.api.dto.TeamDepartment;
import com.timecontour.projects.api.dto.TeamMember;
import com.timecontour.projects.internal.entity.Project;
import com.timecontour.projects.internal.entity.ProjectAiUsage;
import com.timecontour.projects.internal.repository.ProjectAiUsageRepository;
import com.timecontour.projects.internal.config.ProjectProperties;
import com.timecontour.projects.internal.mapper.ProjectMapper;
import com.timecontour.projects.internal.repository.DepartmentRepository;
import com.timecontour.projects.internal.repository.ProjectMemberRepository;
import com.timecontour.projects.internal.repository.ProjectRepository;
import com.timecontour.shared.Checks;

import java.time.*;
import java.util.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectAccessImpl implements ProjectAccess {
    private final ProjectRepository projectRepository;

    private final ProjectAiUsageRepository projectAiUsageRepository;

    private final ProjectProperties projectProperties;

    private final DepartmentRepository departmentRepository;

    private final ProjectMemberRepository projectMemberRepository;

    private final UserDirectory userDirectory;

    /**
     * Проверяет участие пользователя в выбранном проекте.
     */
    public boolean participant(UUID project, UUID user) {
        return projectMemberRepository.existsByProjectIdAndUserId(project, user);
    }

    /**
     * Возвращает идентификаторы проектов, доступных для фоновой обработки.
     */
    public List<UUID> projectIds() {
        return projectRepository.ids();
    }

    /**
     * Устанавливает блокировку проекта в базе данных в текущей транзакции.
     */
    @Transactional
    public void lock(UUID id) {
        projectRepository.lock(id).orElseThrow(Checks::missing);
    }

    /**
     * Возвращает настроенный часовой пояс проекта.
     */
    public String timezone(UUID project) {
        return projectRepository.findById(project).orElseThrow(Checks::missing).getTimezone();
    }

    /**
     * Загружает согласованный снимок данных проекта или группы задач.
     */
    public Team snapshot(UUID project) {
        return load(project, null, false);
    }

    /**
     * Атомарно резервирует генерацию или отклоняет запрос при исчерпании суточного лимита.
     */
    @Transactional
    public boolean reserve(UUID project, Instant now) {
        Project projectEntity = projectRepository.lock(project).orElseThrow(Checks::missing);
        ProjectAiUsage usage = projectAiUsageRepository.findById(project)
            .orElseGet(() -> projectAiUsageRepository.save(new ProjectAiUsage(project, projectProperties.defaultAiDailyLimit())));
        return usage.reserve(now.atZone(ZoneId.of(projectEntity.getTimezone())).toLocalDate());
    }

    /**
     * Загружает контекст проекта после проверки права на чтение.
     */
    public Team read(UUID project, UUID user) {
        return load(project, Objects.requireNonNull(user), false);
    }

    /**
     * Загружает проект с блокировкой в базе данных после проверки доступа.
     */
    @Transactional
    public Team write(UUID project, UUID user) {
        return load(project, Objects.requireNonNull(user), true);
    }

    /**
     * Загружает данные проекта и проверяет доступ пользователя.
     */
    private Team load(UUID id, UUID user, boolean lock) {
        Project p = (lock ? projectRepository.lock(id) : projectRepository.findById(id)).orElseThrow(Checks::missing);
        Map<UUID, TeamMember> rows = projectMemberRepository.findByProjectId(id).stream().map(ProjectMapper::member)
            .collect(Collectors.toMap(TeamMember::id, m -> m));
        TeamMember me = rows.values().stream().filter(m -> m.userId().equals(user)).findFirst().orElse(null);
        boolean admin = user != null && userDirectory.admin(user);
        Checks.allow(user == null || admin || me != null);
        List<TeamDepartment> units = departmentRepository.findByProjectIdOrderByCode(id).stream()
            .map(d -> new TeamDepartment(d.getId(), d.getCode(), d.getName(), d.getKind())).toList();
        return new Team(id, p.getName(), p.getTimezone(), units, rows, me, admin);
    }
}
