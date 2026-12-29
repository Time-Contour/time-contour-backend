package com.timecontour;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
public class TimecontourApplication {

    /**
     * Запускает приложение Spring Boot.
     */
    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(TimecontourApplication.class);
        app.run(args);
    }
}
