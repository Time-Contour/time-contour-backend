package com.timecontour.projects.internal.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import com.timecontour.projects.internal.entity.Project;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.*;

public interface ProjectRepository extends JpaRepository<Project, UUID> {
    /**
     * Устанавливает блокировку проекта в базе данных в текущей транзакции.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Project p where id=:id")
    Optional<Project> lock(UUID id);

    /**
     * Проверяет наличие записи с указанным кодом.
     */
    boolean existsByCode(String code);

    /**
     * Возвращает страницу проектов, доступных участнику.
     */
    @Query("""
        select p from Project p
        where (:admin = true or exists (select m.id from ProjectMember m where m.projectId = p.id and m.userId = :userId))
        and locate(:search, lower(concat(p.name, ' ', p.code))) > 0
        """)
    Page<Project> findVisibleTo(UUID userId, boolean admin, String search, Pageable pageable);

    /**
     * Возвращает идентификаторы проектов без загрузки сущностей.
     */
    @Query("select p.id from Project p order by p.id")
    List<UUID> ids();
}
