package com.timecontour.construction.internal.application.port.out;

import com.timecontour.construction.internal.domain.Department;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DepartmentStore {

    List<Department> findByProjectIdOrderByNameAsc(UUID projectId);

    Optional<Department> findByIdAndProjectId(UUID departmentId, UUID projectId);

    Optional<Department> findByProjectIdAndCode(UUID projectId, String code);

    <S extends Department> S save(S department);
}
