package com.timecontour.risks.internal.repository;

import com.timecontour.risks.internal.dto.SeverityTotal;
import com.timecontour.risks.internal.entity.AiRisk;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.*;

public interface RiskRepository extends JpaRepository<AiRisk, UUID>, JpaSpecificationExecutor<AiRisk> {
    /** Группирует все актуальные риски проекта одним запросом без загрузки карточек. */
    @Query("""
        select new com.timecontour.risks.internal.dto.SeverityTotal(r.severity, count(r))
        from AiRisk r where r.projectId = :projectId and r.current = true
        group by r.severity
        """)
    List<SeverityTotal> countBySeverity(UUID projectId);

    /**
     * Находит актуальные риски проекта по набору отпечатков анализа.
     */
    List<AiRisk> findByProjectIdAndCurrentTrueAndFingerprintIn(UUID project, Collection<String> keys);

    /**
     * Находит риск по идентификатору в пределах указанного проекта.
     */
    Optional<AiRisk> findByProjectIdAndId(UUID project, UUID id);
}
