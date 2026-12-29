package com.timecontour.risks.internal.repository;

import com.timecontour.risks.internal.entity.AiRisk;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.*;

public interface RiskRepository extends JpaRepository<AiRisk, UUID>, JpaSpecificationExecutor<AiRisk> {
    /**
     * Finds records by project id and current true and fingerprint in.
     */
    List<AiRisk> findByProjectIdAndCurrentTrueAndFingerprintIn(UUID project, Collection<String> keys);

    /**
     * Finds records by project id and id.
     */
    Optional<AiRisk> findByProjectIdAndId(UUID project, UUID id);
}
