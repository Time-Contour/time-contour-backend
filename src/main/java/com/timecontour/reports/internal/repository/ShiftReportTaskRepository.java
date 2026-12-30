package com.timecontour.reports.internal.repository;

import com.timecontour.reports.internal.entity.ShiftReportTask;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShiftReportTaskRepository extends JpaRepository<ShiftReportTask, UUID> {
    List<ShiftReportTask> findByShiftReportIdOrderByTaskId(UUID reportId);
    boolean existsByTaskId(UUID taskId);
}
