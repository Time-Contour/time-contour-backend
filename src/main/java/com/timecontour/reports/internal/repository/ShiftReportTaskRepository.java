package com.timecontour.reports.internal.repository;

import com.timecontour.reports.internal.entity.ShiftReportTask;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ShiftReportTaskRepository extends JpaRepository<ShiftReportTask, UUID> {
    /**
     * Загружает связи указанного отчёта в стабильном порядке идентификаторов задач.
     */
    List<ShiftReportTask> findByShiftReportIdOrderByTaskId(UUID reportId);

    /**
     * Загружает связи всех выбранных отчётов одним запросом.
     */
    List<ShiftReportTask> findByShiftReportIdInOrderByShiftReportIdAscTaskIdAsc(Collection<UUID> reportIds);

    /**
     * Проверяет, включена ли задача хотя бы в один сменный отчёт.
     */
    boolean existsByTaskId(UUID taskId);
}
