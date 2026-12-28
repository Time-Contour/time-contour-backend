package com.timecontour.construction.internal.projects.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Getter
@Entity
@Table(name = "departments", uniqueConstraints = @UniqueConstraint(
        name = "departments_project_code_uq", columnNames = {"project_id", "code"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Department {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 160)
    private String name;

    @Builder
    private Department(Project project, String code, String name) {
        this.project = project;
        this.code = code;
        this.name = name;
    }
}
