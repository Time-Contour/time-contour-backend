package com.timecontour.projects.internal.mapper;

import com.timecontour.projects.api.dto.TeamMember;
import com.timecontour.projects.api.dto.TeamDepartment;
import com.timecontour.projects.internal.dto.ProjectView;
import com.timecontour.projects.internal.entity.Project;
import com.timecontour.projects.internal.entity.ProjectMember;
import com.timecontour.projects.internal.entity.Department;
import org.mapstruct.Mapping;
import com.timecontour.shared.MapStructConfig;
import org.mapstruct.Mapper;

@Mapper(config = MapStructConfig.class)
public interface ProjectMapper {
    /**
     * Преобразует сущность участника проекта в DTO.
     */
    TeamMember member(ProjectMember member);

    /**
     * Преобразует сущность отдела в DTO.
     */
    TeamDepartment department(Department department);

    /**
     * Объединяет данные проекта и необязательного участия пользователя.
     */
    @Mapping(target = "id", source = "project.id")
    @Mapping(target = "role", source = "member.role")
    @Mapping(target = "departmentId", source = "member.departmentId")
    @Mapping(target = "memberId", source = "member.id")
    @Mapping(target = "departmentName", source = "departmentName")
    @Mapping(target = "admin", source = "admin")
    ProjectView project(Project project, ProjectMember member, String departmentName, boolean admin);
}
