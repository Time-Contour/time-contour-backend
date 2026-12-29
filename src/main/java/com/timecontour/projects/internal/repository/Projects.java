package com.timecontour.projects.internal.repository;

import com.timecontour.projects.internal.entity.Project;
import org.springframework.data.jpa.repository.*;
import jakarta.persistence.LockModeType;
import java.util.*;

public interface Projects extends JpaRepository<Project,UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Project p where id=:id")
    Optional<Project> lock(UUID id);
    boolean existsByCode(String code);
    @Query("select p.id from Project p order by p.id")
    List<UUID> ids();
}
