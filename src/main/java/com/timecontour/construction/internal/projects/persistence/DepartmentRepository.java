package com.timecontour.construction.internal.projects.persistence;

import com.timecontour.construction.internal.projects.application.port.out.DepartmentStore;
import com.timecontour.construction.internal.projects.domain.Department;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DepartmentRepository extends JpaRepository<Department, UUID>, DepartmentStore {
    List<Department> findByProjectIdOrderByNameAsc(UUID projectId);
    Optional<Department> findByIdAndProjectId(UUID id, UUID projectId);
    Optional<Department> findByProjectIdAndCode(UUID projectId, String code);
}
