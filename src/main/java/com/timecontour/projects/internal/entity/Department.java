package com.timecontour.projects.internal.entity;

import com.timecontour.projects.api.DepartmentKind;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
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

    @Enumerated(EnumType.STRING)
    private DepartmentKind kind;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    /**
     * Создаёт отдел указанного проекта с кодом, названием и типом.
     */
    public Department(UUID projectId, String code, String name, DepartmentKind kind) {
        this.projectId = projectId;
        this.kind = kind;
        rename(code, name);
    }

    /**
     * Обновляет редактируемые поля отдела.
     */
    public void rename(String code, String name) {
        this.code = code;
        this.name = name;
    }
}
