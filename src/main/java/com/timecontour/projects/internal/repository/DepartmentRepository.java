package com.timecontour.projects.internal.repository;

import com.timecontour.projects.internal.entity.Department;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartmentRepository extends JpaRepository<Department, UUID> {
    /**
     * Finds records by project id order by code.
     */
    List<Department> findByProjectIdOrderByCode(UUID id);
}
