package com.timecontour.risks.internal.repository;

import com.timecontour.risks.internal.entity.AiRisk;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.*;

public interface RiskRepository extends JpaRepository<AiRisk, UUID>, JpaSpecificationExecutor<AiRisk> {
    /**
     * Находит актуальные риски проекта по набору отпечатков анализа.
     */
    List<AiRisk> findByProjectIdAndCurrentTrueAndFingerprintIn(UUID project, Collection<String> keys);

    /**
     * Находит записи по идентификаторам проекта и ресурса.
     */
    Optional<AiRisk> findByProjectIdAndId(UUID project, UUID id);
}
