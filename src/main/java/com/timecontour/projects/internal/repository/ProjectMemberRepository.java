package com.timecontour.projects.internal.repository;

import java.util.Collection;

import com.timecontour.projects.internal.entity.ProjectMember;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, UUID> {
    /**
     * Находит участников по идентификатору проекта.
     */
    List<ProjectMember> findByProjectId(UUID id);

    /**
     * Находит записи об участии по идентификатору пользователя.
     */
    List<ProjectMember> findByUserId(UUID id);

    /**
     * Загружает членство пользователя только для проектов текущей страницы.
     */
    List<ProjectMember> findByUserIdAndProjectIdIn(UUID userId, Collection<UUID> projectIds);

    /**
     * Проверяет, является ли пользователь участником проекта.
     */
    boolean existsByProjectIdAndUserId(UUID projectId, UUID userId);
}
