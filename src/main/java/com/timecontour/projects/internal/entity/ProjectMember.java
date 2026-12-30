package com.timecontour.projects.internal.entity;

import com.timecontour.projects.api.Role;
import jakarta.persistence.*;

import java.util.UUID;

import lombok.*;

@Entity
@Table(name = "project_members", uniqueConstraints = @UniqueConstraint(columnNames = {"project_id", "user_id"}))
@Getter
@NoArgsConstructor
public class ProjectMember {
    @Id
    @GeneratedValue
    private UUID id;

    private UUID projectId;

    private UUID userId;

    @Enumerated(EnumType.STRING)
    private Role role;

    private UUID departmentId;

    private UUID supervisorMemberId;

    /**
     * Создаёт участие пользователя в указанном проекте до назначения его роли и отдела.
     */
    public ProjectMember(UUID projectId, UUID userId) {
        this.projectId = projectId;
        this.userId = userId;
    }

    /**
     * Записывает проверенные роль, отдел и непосредственного руководителя участника.
     */
    public void assign(Role role, UUID department, UUID supervisor) {
        this.role = role;
        departmentId = department;
        supervisorMemberId = supervisor;
    }
}
