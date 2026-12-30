package com.timecontour.identity;

import com.timecontour.identity.internal.config.JwtConfig;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Map;
import javax.crypto.SecretKey;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.StandardEnvironment;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtConfigTests {

    @TempDir
    private Path configDirectory;

    /**
     * Проверяет локальный запуск с резервной конфигурацией JWT без дополнительных файлов окружения.
     */
    @Test
    void localStartupUsesFallbackWithoutAdditionalEnvFiles() {
        try (ConfigurableApplicationContext applicationContext = application().run()) {
            assertTrue(applicationContext.getBean(SecretKey.class).getEncoded().length >= 32);
            assertEquals("time-contour-local", applicationContext.getEnvironment().getProperty("app.jwt.issuer"));
            assertFalse(Files.exists(configDirectory.resolve(".env.local")));
        }
    }

    /**
     * Проверяет приоритет переданных значений секрета и издателя над локальными настройками.
     */
    @Test
    void injectedDockerValuesOverrideDevelopmentFallback() {
        String dockerSecret = Base64.getEncoder().encodeToString(new byte[32]);
        try (ConfigurableApplicationContext applicationContext = application().run(
            "--app.jwt.secret=" + dockerSecret,
            "--app.jwt.issuer=time-contour"
        )) {
            assertArrayEquals(
                Base64.getDecoder().decode(dockerSecret),
                applicationContext.getBean(SecretKey.class).getEncoded()
            );
            assertEquals("time-contour", applicationContext.getEnvironment().getProperty("app.jwt.issuer"));
        }
    }

    /**
     * Создаёт изолированное тестовое приложение без системных переменных окружения.
     */
    private SpringApplication application() {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);

        SpringApplication application = new SpringApplication(JwtConfig.class);
        application.setEnvironment(environment);
        application.setDefaultProperties(Map.of(
            "app.jwt.secret", "dGltZS1jb250b3VyLWxvY2FsLWRldmVsb3BtZW50LXNpZ25pbmcta2V5LW9ubHk=",
            "app.jwt.issuer", "time-contour-local",
            "spring.main.web-application-type", "none",
            "spring.main.banner-mode", "off"
        ));
        return application;
    }
}
