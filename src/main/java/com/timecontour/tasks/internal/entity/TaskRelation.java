package com.timecontour.tasks.internal.entity;

import jakarta.persistence.*;
import java.util.UUID;
import lombok.*;

@Getter
@Entity
@NoArgsConstructor
@Table(name = "task_relations", uniqueConstraints = @UniqueConstraint(columnNames = {"task_id", "related_task_id"}))
public class TaskRelation {
    @Id
    @GeneratedValue
    private UUID id;
    private UUID taskId, relatedTaskId;

    public TaskRelation(UUID a, UUID b) {
        boolean ordered = a.toString().compareTo(b.toString()) < 0;
        taskId = ordered ? a : b;
        relatedTaskId = ordered ? b : a;
    }
}
