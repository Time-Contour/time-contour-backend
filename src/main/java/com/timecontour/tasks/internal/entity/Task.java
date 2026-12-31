package com.timecontour.tasks.internal.entity;

import com.timecontour.shared.AnalysisState;

import com.timecontour.tasks.internal.dto.TaskInput;
import jakarta.persistence.*;

import java.time.*;
import java.util.*;

import lombok.Getter;

import static com.timecontour.shared.Checks.*;

@Getter
@Entity
@Table(name = "tasks", uniqueConstraints = @UniqueConstraint(columnNames = {"project_id", "code"}))
@AttributeOverride(name = "aiStatus", column = @Column(name = "ai_analysis_status"))
public class Task extends AnalysisState {
    @Id
    @GeneratedValue
    private UUID id;

    private UUID projectId;

    private UUID departmentId;

    private UUID assigneeMemberId;

    private String code;

    private String title;

    private String description;

    @Enumerated(EnumType.STRING)
    private TaskStatus status;

    private LocalDate plannedStart;

    private LocalDate plannedEnd;

    private String location;

    /** Версия содержимого для форм редактирования. Фоновый анализ её не меняет. */
    private long version;

    private Instant createdAt;

    private Instant updatedAt;

    /**
     * Конструктор для восстановления задачи средствами JPA.
     */
    protected Task() {
    }

    /**
     * Создаёт задачу проекта и фиксирует момент её создания до заполнения плановых данных.
     */
    public Task(UUID projectId, Instant now) {
        this.projectId = projectId;
        createdAt = now;
    }

    /**
     * Проверяет и обновляет плановые параметры задачи.
     */
    public void plan(TaskInput input, Instant now) {
        require(input.plannedStart() == null || !input.plannedStart().isAfter(input.plannedEnd()),
            "Проверьте сроки.");
        TaskStatus nextStatus = input.status() == null
            ? (status == null ? TaskStatus.OPEN : status) : TaskStatus.parse(input.status());
        String nextCode = input.code().strip();
        String nextTitle = input.title().strip();
        if (Objects.equals(departmentId, input.departmentId()) && Objects.equals(code, nextCode)
            && Objects.equals(title, nextTitle) && Objects.equals(description, input.description())
            && Objects.equals(plannedStart, input.plannedStart()) && Objects.equals(plannedEnd, input.plannedEnd())
            && Objects.equals(location, input.location()) && Objects.equals(status, nextStatus)) {
            return;
        }
        departmentId = input.departmentId();
        code = nextCode;
        title = nextTitle;
        description = input.description();
        plannedStart = input.plannedStart();
        plannedEnd = input.plannedEnd();
        location = input.location();
        status = nextStatus;
        changed(now);
    }

    /**
     * Сохраняет статус и возвращает задачу в очередь только при его изменении.
     */
    public void changeStatus(TaskStatus nextStatus, Instant now) {
        require(nextStatus != null, "Недопустимый статус задачи.");
        if (!nextStatus.equals(status)) {
            status = nextStatus;
            changed(now);
        }
    }

    /**
     * Назначает исполнителя и сбрасывает анализ при изменении назначения.
     */
    public void assign(UUID memberId, Instant now) {
        if (!Objects.equals(assigneeMemberId, memberId)) {
            assigneeMemberId = memberId;
            changed(now);
        }
    }

    /**
     * Фиксирует изменение бизнес-данных задачи, отменяет текущее резервирование AI и сбрасывает число попыток.
     *
     * @param now момент изменения задачи
     */
    public void changed(Instant now) {
        if (id != null) {
            version++;
        }
        updatedAt = now;
        resetAnalysis();
    }
}
