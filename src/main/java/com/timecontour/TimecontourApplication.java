package com.timecontour;

import org.springframework.boot.SpringApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

import java.util.Map;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@EnableFeignClients(basePackages = "com.timecontour.construction.internal.infrastructure.ai.deepseek")
public class TimecontourApplication {

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(TimecontourApplication.class);
        application.setDefaultProperties(Map.of(
                "spring.profiles.default", "local",
                "spring.ai.model.chat", "none"
        ));
        application.run(args);
    }
}
