package com.timecontour.projects.internal.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import com.timecontour.projects.internal.entity.Department;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartmentRepository extends JpaRepository<Department, UUID> {
    /**
     * Находит отделы проекта с сортировкой по коду.
     */
    List<Department> findByProjectIdOrderByCode(UUID id);

    /**
     * Возвращает страницу отделов выбранного проекта.
     */
    Page<Department> findByProjectId(UUID id, Pageable pageable);
}
