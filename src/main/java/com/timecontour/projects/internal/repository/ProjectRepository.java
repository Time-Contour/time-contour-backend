package com.timecontour.projects.internal.repository;

import com.timecontour.projects.internal.entity.Project;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.*;

public interface ProjectRepository extends JpaRepository<Project, UUID> {
    /**
     * Acquires the project database lock inside the current transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Project p where id=:id")
    Optional<Project> lock(UUID id);

    /**
     * Checks whether a record exists by code.
     */
    boolean existsByCode(String code);

    /**
     * Returns project identifiers without loading their entities.
     */
    @Query("select p.id from Project p order by p.id")
    List<UUID> ids();
}
