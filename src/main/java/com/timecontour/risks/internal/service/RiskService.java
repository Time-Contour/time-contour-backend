package com.timecontour.risks.internal.service;

import com.timecontour.risks.internal.dto.RiskFeed;
import com.timecontour.risks.internal.dto.RiskPreview;
import com.timecontour.risks.internal.dto.RiskStatusRequest;
import com.timecontour.risks.internal.entity.AiRisk.*;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.*;

import static com.timecontour.shared.Checks.*;

public interface RiskService {
    /**
     * Returns the resources visible to the requesting user.
     */
    RiskFeed list(UUID user, UUID id, Status status, Severity severity, String category, Integer page);

    /**
     * Returns the risk history associated with the selected task.
     */
    RiskFeed history(UUID user, UUID id, UUID task, Status status, Severity severity, Boolean current, Integer page);

    /**
     * Returns a lightweight preview of the latest current risk associated with the task.
     */
    List<RiskPreview> preview(UUID user, UUID project, UUID task);

    /**
     * Applies the requested change after checking permissions and current state.
     */
    void change(UUID user, UUID id, UUID risk, RiskStatusRequest input);
}
