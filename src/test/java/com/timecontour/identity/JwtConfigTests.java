package com.timecontour.identity;

import com.timecontour.identity.internal.config.JwtConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.StandardEnvironment;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtConfigTests {

    @TempDir
    private Path configDirectory;

    @BeforeEach
    void prepareConfig() throws IOException {
        try (var config = getClass().getResourceAsStream("/application-local.yaml")) {
            String yaml = new String(config.readAllBytes(), StandardCharsets.UTF_8);
            yaml = yaml.replace("${JWT_SECRET:dGltZS1jb250b3VyLWxvY2FsLWRldmVsb3BtZW50LXNpZ25pbmcta2V5LW9ubHk=}",
                    "dGltZS1jb250b3VyLWxvY2FsLWRldmVsb3BtZW50LXNpZ25pbmcta2V5LW9ubHk=");
            yaml = yaml.replace("${JWT_ISSUER:time-contour-local}", "time-contour-local");
            Files.writeString(configDirectory.resolve("application-local.yaml"), yaml, StandardCharsets.UTF_8);
        }
    }

    @Test
    void localStartupUsesFallbackWithoutAdditionalEnvFiles() {
        try (var applicationContext = application().run()) {
            assertTrue(applicationContext.getBean(SecretKey.class).getEncoded().length >= 32);
            assertEquals("time-contour-local", applicationContext.getEnvironment().getProperty("app.jwt.issuer"));
            assertFalse(Files.exists(configDirectory.resolve(".env.local")));
        }
    }

    @Test
    void injectedDockerValuesOverrideDevelopmentFallback() {
        String dockerSecret = Base64.getEncoder().encodeToString(new byte[32]);
        try (var applicationContext = application().run(
                "--JWT_SECRET=" + dockerSecret,
                "--JWT_ISSUER=time-contour"
        )) {
            assertArrayEquals(
                    Base64.getDecoder().decode(dockerSecret),
                    applicationContext.getBean(SecretKey.class).getEncoded()
            );
            assertEquals("time-contour", applicationContext.getEnvironment().getProperty("app.jwt.issuer"));
        }
    }

    private SpringApplication application() {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);

        SpringApplication application = new SpringApplication(JwtConfig.class);
        application.setEnvironment(environment);
        application.setDefaultProperties(Map.of(
                "spring.config.location", configDirectory.resolve("application-local.yaml").toUri().toString(),
                "spring.main.web-application-type", "none",
                "spring.main.banner-mode", "off"
        ));
        return application;
    }
}
