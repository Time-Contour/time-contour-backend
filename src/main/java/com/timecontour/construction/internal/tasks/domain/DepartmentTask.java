package com.timecontour.construction.internal.tasks.domain;

import com.timecontour.construction.internal.domain.ConstructionRuleViolationException;
import com.timecontour.construction.internal.projects.domain.Department;
import com.timecontour.construction.internal.projects.domain.Project;
import com.timecontour.construction.internal.works.domain.WorkItem;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Getter
@Entity
@Table(name = "department_tasks")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DepartmentTask {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    @Column(nullable = false, length = 220)
    private String title;

    @Column(length = 1200)
    private String description;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "expected_ready_date")
    private LocalDate expectedReadyDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private DepartmentTaskStatus status;

    @Column(name = "assignee_user_id")
    private UUID assigneeUserId;

    @Column(name = "blocker_reason", length = 500)
    private String blockerReason;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "department_task_works",
            joinColumns = @JoinColumn(name = "task_id"),
            inverseJoinColumns = @JoinColumn(name = "work_id"))
    private Set<WorkItem> workItems = new HashSet<>();

    @Version
    private long version;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    @Builder
    private DepartmentTask(Project project, Department department, String title, String description,
                           LocalDate dueDate, LocalDate expectedReadyDate, DepartmentTaskStatus status,
                           UUID assigneeUserId, String blockerReason, Set<WorkItem> workItems) {
        this.project = project;
        this.department = department;
        this.title = title;
        this.description = description;
        this.dueDate = dueDate;
        this.expectedReadyDate = expectedReadyDate;
        this.status = status == null ? DepartmentTaskStatus.OPEN : status;
        this.assigneeUserId = assigneeUserId;
        this.blockerReason = blockerReason;
        if (workItems != null) {
            this.workItems.addAll(workItems);
        }
    }

    public Set<WorkItem> getWorkItems() {
        return Collections.unmodifiableSet(workItems);
    }

    public void updateStatus(DepartmentTaskStatus newStatus, LocalDate expectedReadyDate, String blockerReason) {
        if (newStatus == null) {
            throw new ConstructionRuleViolationException("Статус задачи обязателен.");
        }
        if (newStatus == DepartmentTaskStatus.BLOCKED
                && (blockerReason == null || blockerReason.isBlank())) {
            throw new ConstructionRuleViolationException("Для заблокированной задачи укажите причину.");
        }
        this.status = newStatus;
        this.expectedReadyDate = expectedReadyDate;
        this.blockerReason = newStatus == DepartmentTaskStatus.BLOCKED ? blockerReason.strip() : null;
    }
}
