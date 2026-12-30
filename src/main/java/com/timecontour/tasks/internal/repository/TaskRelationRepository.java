package com.timecontour.tasks.internal.repository;

import com.timecontour.tasks.internal.entity.TaskRelation;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.*;

public interface TaskRelationRepository extends JpaRepository<TaskRelation, UUID> {
    /**
     * Загружает связи, затрагивающие любую из указанных задач.
     */
    @Query("select r from TaskRelation r where r.taskId in :ids or r.relatedTaskId in :ids")
    List<TaskRelation> touching(Collection<UUID> ids);

    /**
     * Находит записи по идентификаторам исходной и связанной задач.
     */
    Optional<TaskRelation> findByTaskIdAndRelatedTaskId(UUID a, UUID b);
}
