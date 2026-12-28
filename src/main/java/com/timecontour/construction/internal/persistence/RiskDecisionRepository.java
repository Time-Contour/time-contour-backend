package com.timecontour.construction.internal.persistence;

import com.timecontour.construction.internal.domain.RiskDecision;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RiskDecisionRepository extends JpaRepository<RiskDecision, UUID> {
    @EntityGraph(attributePaths = "workItem")
    List<RiskDecision> findByProjectIdOrderByCreatedAtDesc(UUID projectId);
}
