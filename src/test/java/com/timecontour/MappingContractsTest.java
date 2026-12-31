package com.timecontour;

import com.timecontour.notifications.internal.entity.NotificationKind;
import com.timecontour.notifications.internal.entity.NotificationKindConverter;
import com.timecontour.notifications.internal.entity.UserNotification;
import com.timecontour.notifications.internal.mapper.NotificationMapper;
import com.timecontour.projects.internal.entity.Project;
import com.timecontour.projects.internal.mapper.ProjectMapper;
import com.timecontour.reports.internal.entity.ShiftReport;
import com.timecontour.reports.internal.mapper.ShiftReportMapper;
import com.timecontour.shared.AiAnalysisStatus;
import com.timecontour.tasks.internal.dto.TaskInput;
import com.timecontour.tasks.internal.entity.Task;
import com.timecontour.tasks.internal.entity.TaskComment;
import com.timecontour.tasks.internal.entity.TaskStatus;
import com.timecontour.tasks.internal.mapper.TaskMapper;
import com.timecontour.tasks.internal.mapper.TaskSnapshotMapper;
import com.timecontour.tasks.api.dto.TaskSnapshot;
import com.timecontour.projects.internal.dto.ProjectView;
import com.timecontour.reports.internal.dto.ShiftReportView;
import com.timecontour.reports.api.dto.ShiftReportSnapshot;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MappingContractsTest {
    /**
     * Проверяет значения enum, переходы анализа и преобразование задачи в снимок и DTO.
     */
    @Test
    void taskMappingPreservesStatusesAndSnapshot() {
        Instant now = Instant.parse("2026-12-30T12:00:00Z");
        UUID departmentId = UUID.randomUUID();
        Task task = new Task(UUID.randomUUID(), now);
        task.plan(new TaskInput(departmentId, null, "T-1", "Проверка", null, null,
            LocalDate.of(2027, 1, 1), "BLOCKED", null, null, null), now);
        assertTrue(task.claim(now, Duration.ofMinutes(1), 1));

        TaskMapper taskMapper = Mappers.getMapper(TaskMapper.class);
        assertEquals(now, taskMapper.of(task, Set.of()).createdAt());
        assertEquals(TaskStatus.BLOCKED, taskMapper.of(task, Set.of("edit")).status());
        assertEquals(AiAnalysisStatus.PROCESSING, taskMapper.of(task, Set.of("edit")).aiStatus());
        task.fail(now, 1, Duration.ofHours(1));
        assertEquals(AiAnalysisStatus.FAILED, task.getAiStatus());

        TaskComment comment = new TaskComment(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "Текст", now);
        TaskSnapshotMapper snapshotMapper = Mappers.getMapper(TaskSnapshotMapper.class);
        TreeSet<UUID> neighbors = new TreeSet<>(Set.of(UUID.randomUUID()));
        TaskSnapshot snapshot = snapshotMapper.toSnapshot(task, List.of(comment), neighbors);
        neighbors.clear();
        assertEquals("BLOCKED", snapshot.status());
        assertEquals("Текст", snapshot.comments().getFirst().text());
        assertEquals(now, snapshot.comments().getFirst().at());
        assertEquals(1, snapshot.relatedTaskIds().size());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.relatedTaskIds().clear());
    }

    /**
     * Проверяет nullable-участника проекта и сохранение вычисляемых полей отчёта.
     */
    @Test
    void projectAndReportMappingPreserveOptionalValues() {
        ProjectMapper projectMapper = Mappers.getMapper(ProjectMapper.class);
        Project project = Project.builder().code("P-1").name("Проект").build();
        ProjectView projectView = projectMapper.project(project, null, null, true);
        assertEquals("P-1", projectView.code());
        assertNull(projectView.role());
        assertNull(projectView.memberId());
        assertTrue(projectView.admin());

        ShiftReportMapper shiftReportMapper = Mappers.getMapper(ShiftReportMapper.class);
        ShiftReport report = new ShiftReport(UUID.randomUUID(), UUID.randomUUID(),
            LocalDate.of(2026, 12, 30), "Описание", Instant.EPOCH);
        ShiftReportView view = shiftReportMapper.toView(report, "Автор", true);
        assertEquals("Автор", view.authorName());
        assertEquals(AiAnalysisStatus.PENDING, view.aiStatus());
        assertTrue(view.editable());
        List<UUID> tasks = new ArrayList<>(List.of(UUID.randomUUID()));
        ShiftReportSnapshot snapshot = shiftReportMapper.toSnapshot(report, tasks);
        tasks.clear();
        assertEquals(1, snapshot.taskIds().size());
    }

    /**
     * Проверяет сохранение существующих строчных значений уведомлений в БД и API.
     */
    @Test
    void notificationKindKeepsExistingWireAndDatabaseValues() {
        NotificationKindConverter converter = new NotificationKindConverter();
        NotificationMapper notificationMapper = Mappers.getMapper(NotificationMapper.class);
        for (NotificationKind kind : NotificationKind.values()) {
            assertEquals(kind, converter.convertToEntityAttribute(converter.convertToDatabaseColumn(kind)));
            UserNotification notification = new UserNotification(UUID.randomUUID(), "Уведомление", kind);
            assertEquals(kind.value(), notificationMapper.toView(notification).kind());
        }
        assertEquals("success", converter.convertToDatabaseColumn(NotificationKind.SUCCESS));
    }
}
