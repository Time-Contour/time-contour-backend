package com.timecontour.shared;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    /**
     * Предоставляет системные часы UTC для согласованного получения времени в сервисах.
     */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
