package com.timecontour.projects.internal.mapper;

import com.timecontour.projects.api.dto.TeamMember;
import com.timecontour.projects.internal.dto.ProjectView;
import com.timecontour.projects.internal.entity.Project;
import com.timecontour.projects.internal.entity.ProjectMember;

public final class ProjectMapper {
    /**
     * Запрещает создание экземпляра статического маппера проектов.
     */
    private ProjectMapper() {
    }

    /**
     * Преобразует сущность участника проекта в DTO с ролью, отделом и руководителем.
     */
    public static TeamMember member(ProjectMember row) {
        return new TeamMember(row.getId(), row.getUserId(), row.getRole(),
            row.getDepartmentId(), row.getSupervisorMemberId());
    }

    /**
     * Преобразует проект и сведения об участии в DTO ответа.
     */
    public static ProjectView project(Project p, ProjectMember member, String department, boolean admin) {
        return new ProjectView(p.getId(), p.getCode(), p.getName(), p.getPlanStartDate(), p.getPlanEndDate(),
            p.getTimezone(), p.getLocation(), p.getDescription(), member == null ? null : member.getRole(),
            member == null ? null : member.getDepartmentId(), department, member == null ? null : member.getId(), admin);
    }
}
