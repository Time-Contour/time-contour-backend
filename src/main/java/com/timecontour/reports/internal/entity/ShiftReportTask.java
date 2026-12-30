package com.timecontour.reports.internal.entity;

import jakarta.persistence.*;

import java.util.UUID;

import lombok.Getter;

/**
 * Связь между сменным отчётом и задачей того же проекта.
 */
@Entity
@Getter
@Table(name = "shift_report_tasks")
public class ShiftReportTask {
    @Id
    @GeneratedValue
    private UUID id;

    private UUID projectId;

    private UUID shiftReportId;

    private UUID taskId;

    /**
     * Конструктор для восстановления связи отчёта и задачи средствами JPA.
     */
    protected ShiftReportTask() {
    }

    /**
     * Создаёт связь сменного отчёта с задачей того же проекта.
     */
    public ShiftReportTask(UUID projectId, UUID shiftReportId, UUID taskId) {
        this.projectId = projectId;
        this.shiftReportId = shiftReportId;
        this.taskId = taskId;
    }
}
