package com.timecontour.reports.internal.entity;

import com.timecontour.shared.AnalysisState;

import jakarta.persistence.*;

import java.time.*;
import java.util.Objects;
import java.util.UUID;

import lombok.Getter;

/**
 * Сменный отчёт и состояние его независимого AI-анализа.
 */
@Entity
@Getter
@Table(name = "shift_reports")
public class ShiftReport extends AnalysisState {
    @Id
    @GeneratedValue
    private UUID id;

    private UUID projectId;

    private UUID authorMemberId;

    private LocalDate reportDate;

    private String description;

    private Instant createdAt;

    private Instant updatedAt;

    private String aiInputHash;

    /** Версия содержимого для форм редактирования. Фоновый анализ её не меняет. */
    private long version;

    /**
     * Конструктор для восстановления сменного отчёта средствами JPA.
     */
    protected ShiftReport() {
    }

    /**
     * Создаёт новый сменный отчёт со статусом ожидания AI-анализа.
     *
     * @param projectId идентификатор проекта
     * @param authorMemberId идентификатор автора среди участников проекта
     * @param reportDate календарная дата смены по часовому поясу проекта
     * @param description описание результатов смены
     * @param now момент создания отчёта
     */
    public ShiftReport(UUID projectId, UUID authorMemberId, LocalDate reportDate, String description, Instant now) {
        this.projectId = projectId;
        this.authorMemberId = authorMemberId;
        this.reportDate = reportDate;
        this.description = description;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /**
     * Обновляет описание отчёта и возвращает его в очередь AI только при реальном изменении описания или состава связанных задач.
     *
     * @param description новое описание смены
     * @param tasksChanged признак изменения состава связанных задач
     * @param now момент изменения
     */
    public void edit(String description, boolean tasksChanged, Instant now) {
        if (Objects.equals(this.description, description) && !tasksChanged) {
            return;
        }
        version++;
        this.description = description;
        updatedAt = now;
        resetAnalysis();
        aiInputHash = null;
    }

    /** Сохраняет отпечаток проверенного контекста вместе с результатом анализа отчёта. */
    public void finish(Instant now, String inputHash) {
        finish(now);
        aiInputHash = inputHash;
    }
}
