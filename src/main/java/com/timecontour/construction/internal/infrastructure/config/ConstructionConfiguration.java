package com.timecontour.construction.internal.infrastructure.config;

import com.timecontour.construction.internal.risks.domain.service.RiskCalculator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class ConstructionConfiguration {

    @Bean
    RiskCalculator riskCalculator(Clock clock) {
        return new RiskCalculator(clock);
    }
}
