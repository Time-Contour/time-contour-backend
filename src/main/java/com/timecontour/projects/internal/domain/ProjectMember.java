package com.timecontour.projects.internal.domain;

import com.timecontour.projects.api.*;
import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;

@Entity
@Table(name="project_members",uniqueConstraints=@UniqueConstraint(columnNames={"project_id","user_id"}))
@Getter
@NoArgsConstructor
public class ProjectMember {
    @Id @GeneratedValue private UUID id;
    private UUID projectId;
    private UUID userId;
    @Enumerated(EnumType.STRING) private Role role;
    private UUID departmentId;
    private UUID supervisorMemberId;

    public ProjectMember(UUID projectId, UUID userId) {
        this.projectId = projectId;
        this.userId = userId;
    }

    public void assign(Role role, UUID department, UUID supervisor) {
        this.role = role;
        departmentId = department;
        supervisorMemberId = supervisor;
    }

    public Team.Member view() {
        return new Team.Member(id,userId,role,departmentId,supervisorMemberId);
    }
}
