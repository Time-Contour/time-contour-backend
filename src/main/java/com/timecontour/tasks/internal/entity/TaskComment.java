package com.timecontour.tasks.internal.entity;

import jakarta.persistence.*;

import java.math.*;
import java.time.*;
import java.util.*;

import lombok.*;

@Getter
@Entity
@Table(name = "task_comments")
@NoArgsConstructor
public class TaskComment {
    @Id
    private UUID id;

    private UUID taskId;

    private UUID authorUserId;

    private String text;

    private Instant createdAt;

    private LocalDate reportDate;

    @Column(precision = 14, scale = 3)
    private BigDecimal completedVolumeDelta;

    private Integer workerCount;

    @Column(precision = 6, scale = 2)
    private BigDecimal downtimeHours;

    private String downtimeReason;

    /**
     * Создаёт текстовый комментарий задачи с идентификатором запроса, автором и моментом публикации.
     */
    public TaskComment(UUID id, UUID taskId, UUID authorUserId, String text, Instant now) {
        this.id = id;
        this.taskId = taskId;
        this.authorUserId = authorUserId;
        this.text = text.strip();
        this.createdAt = now;
    }
}
