package com.timecontour.projects.internal.entity;

import jakarta.persistence.*;
import java.util.UUID;
import lombok.*;

@Entity
@Table(name = "departments", uniqueConstraints = @UniqueConstraint(columnNames = {"project_id", "code"}))
@Getter
@NoArgsConstructor
public class Department {
    @Id
    @GeneratedValue
    private UUID id;
    private UUID projectId;
    private String code;
    private String name;
    private String kind;

    public Department(UUID projectId, String code, String name, String kind) {
        this.projectId = projectId;
        this.kind = kind;
        rename(code, name);
    }

    /**
     * Updates the department's editable fields.
     */
    public void rename(String code, String name) {
        this.code = code;
        this.name = name;
    }
}
