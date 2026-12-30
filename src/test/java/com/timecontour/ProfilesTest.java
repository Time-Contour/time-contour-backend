package com.timecontour;

import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfilesTest {
    /**
     * Проверяет возможность переопределения профиля и параметров расписания через окружение.
     */
    @Test
    void commonConfigurationAllowsProfileAndScheduleOverrides() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yaml"));
        Properties properties = yaml.getObject();
        assertEquals("${SPRING_PROFILES_ACTIVE:local}", properties.getProperty("spring.profiles.active"));
        assertEquals("${APP_RISK_SCHEDULE_FIXED_DELAY:PT1H}", properties.getProperty("app.risk.schedule.fixed-delay"));
        assertEquals("${APP_RISK_SCHEDULE_INITIAL_DELAY:PT10S}", properties.getProperty("app.risk.schedule.initial-delay"));
        assertTrue(new ClassPathResource("application-local.yaml").exists());
        assertTrue(new ClassPathResource("application-prod.yaml").exists());
    }
}
