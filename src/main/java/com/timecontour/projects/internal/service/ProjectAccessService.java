package com.timecontour.projects.internal.service;

import com.timecontour.projects.api.*;
import com.timecontour.projects.internal.mapper.ProjectMapper;
import com.timecontour.projects.internal.repository.*;
import com.timecontour.projects.internal.entity.ProjectMember;
import com.timecontour.identity.api.UserDirectory;
import com.timecontour.shared.Checks;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly=true)
public class ProjectAccessService implements ProjectAccess {
    private final Projects projects;
    private final Departments departments;
    private final Members members;
    private final UserDirectory users;

    public boolean participant(UUID project, UUID user) {
        return members.existsByProjectIdAndUserId(project,user);
    }

    public List<UUID> projectIds() { return projects.ids(); }

    @Transactional
    public void lock(UUID id) { projects.lock(id).orElseThrow(Checks::missing); }

    public String timezone(UUID project) {
        return projects.findById(project).orElseThrow(Checks::missing).getTimezone();
    }

    public Team snapshot(UUID project) { return load(project, null, false); }

    @Transactional
    public boolean reserve(UUID project, Instant now) {
        var row = projects.lock(project).orElseThrow(Checks::missing);
        return row.reserve(now.atZone(ZoneId.of(row.getTimezone())).toLocalDate());
    }

    public Team read(UUID project, UUID user) {
        return load(project, Objects.requireNonNull(user), false);
    }

    @Transactional
    public Team write(UUID project, UUID user) {
        return load(project, Objects.requireNonNull(user), true);
    }

    private Team load(UUID id, UUID user, boolean lock) {
        var p = (lock ? projects.lock(id) : projects.findById(id)).orElseThrow(Checks::missing);
        var rows = members.findByProjectId(id).stream().map(ProjectMapper::member)
                .collect(Collectors.toMap(Team.Member::id, m -> m));
        var me = rows.values().stream().filter(m -> m.userId().equals(user)).findFirst().orElse(null);
        boolean admin = user != null && users.admin(user);
        Checks.allow(user == null || admin || me != null);
        var units = departments.findByProjectIdOrderByCode(id).stream()
                .map(d -> new Team.Department(d.getId(),d.getCode(),d.getName(),d.getKind())).toList();
        return new Team(id,p.getName(),p.getTimezone(),units,rows,me,admin);
    }
}
