package com.timecontour.construction.internal.risks.persistence;

import com.timecontour.construction.internal.risks.application.port.out.RiskDecisionStore;
import com.timecontour.construction.internal.risks.domain.RiskDecision;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface RiskDecisionRepository extends JpaRepository<RiskDecision, UUID>, RiskDecisionStore {
    @EntityGraph(attributePaths = "workItem")
    List<RiskDecision> findByProjectIdOrderByCreatedAtDesc(UUID projectId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update RiskDecision decision set decision.responsibleUserId = null where decision.responsibleUserId = :userId")
    int clearResponsibleAssignments(@Param("userId") UUID userId);
}
