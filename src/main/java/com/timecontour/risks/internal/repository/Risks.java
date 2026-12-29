package com.timecontour.risks.internal.repository;

import com.timecontour.risks.internal.entity.AiRisk;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface Risks extends JpaRepository<AiRisk,UUID>,JpaSpecificationExecutor<AiRisk> {
    List<AiRisk> findByProjectIdAndCurrentTrueAndFingerprintIn(UUID project, Collection<String> keys);
    Optional<AiRisk> findByProjectIdAndId(UUID project,UUID id);
}
