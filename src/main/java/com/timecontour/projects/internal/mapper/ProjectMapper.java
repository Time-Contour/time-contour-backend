package com.timecontour.projects.internal.mapper;

import com.timecontour.projects.api.Team;
import com.timecontour.projects.internal.entity.ProjectMember;
import com.timecontour.projects.internal.entity.Project;
import com.timecontour.projects.internal.dto.Organization.ProjectView;

public final class ProjectMapper {
    private ProjectMapper() {}

    public static Team.Member member(ProjectMember row) {
        return new Team.Member(row.getId(), row.getUserId(), row.getRole(),
                row.getDepartmentId(), row.getSupervisorMemberId());
    }

    public static ProjectView project(Project p, ProjectMember member, String department, boolean admin) {
        return new ProjectView(p.getId(), p.getCode(), p.getName(), p.getPlanStartDate(), p.getPlanEndDate(),
                p.getTimezone(), p.getLocation(), p.getDescription(), member == null ? null : member.getRole(),
                member == null ? null : member.getDepartmentId(), department, member == null ? null : member.getId(), admin);
    }
}
