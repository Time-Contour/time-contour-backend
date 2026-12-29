package com.timecontour.tasks.internal.entity;

import java.util.*;
import java.time.*;
import java.math.*;
import jakarta.persistence.*;
import lombok.*;
import com.timecontour.tasks.internal.dto.TaskInput.Comment;

@Getter
@Entity
@Table(name="task_comments")
@NoArgsConstructor
public class TaskComment {
    @Id private UUID id;
    private UUID taskId, authorUserId;
    private String text;
    private Instant createdAt;
    private LocalDate reportDate;
    @Column(precision=14,scale=3) private BigDecimal completedVolumeDelta;
    private Integer workerCount;
    @Column(precision=6,scale=2) private BigDecimal downtimeHours;
    private String downtimeReason;

    public TaskComment(UUID id, UUID task, UUID user, Comment input, Instant now, LocalDate date) {
        this.id=id;
        taskId=task;
        authorUserId=user;
        text=input.text().strip();
        createdAt=now;
        reportDate=date;
        completedVolumeDelta=input.completedVolumeDelta();
        workerCount=input.workerCount();
        downtimeHours=input.downtimeHours();
        downtimeReason=input.downtimeReason();
    }
}
