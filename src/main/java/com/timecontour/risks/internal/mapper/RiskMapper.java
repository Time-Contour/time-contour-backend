package com.timecontour.risks.internal.mapper;

import com.timecontour.risks.internal.dto.RiskView;
import com.timecontour.risks.internal.entity.AiRisk;
import com.timecontour.shared.MapStructConfig;
import org.mapstruct.Mapper;

@Mapper(config = MapStructConfig.class)
public interface RiskMapper {
    /**
     * Преобразует риск в DTO с причиной, последствиями и рекомендациями.
     */
    RiskView of(AiRisk risk);
}
