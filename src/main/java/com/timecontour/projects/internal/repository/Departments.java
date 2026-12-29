package com.timecontour.projects.internal.repository;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import com.timecontour.projects.internal.entity.Department;

public interface Departments extends JpaRepository<Department,UUID> {
    List<Department> findByProjectIdOrderByCode(UUID id);
}
