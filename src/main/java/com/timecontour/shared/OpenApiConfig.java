package com.timecontour.shared;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import java.util.List;

@Configuration
@Profile("local & !prod")
public class OpenApiConfig {
    private static final String BEARER = "bearerAuth";

    /** Описывает REST API, правила пагинации и авторизацию Bearer JWT. */
    @Bean
    OpenAPI timeContourOpenApi() {
        return new OpenAPI()
            .info(new Info().title("Контур сроков").version("v1")
                .description("API проектов, задач, сменных отчётов и AI-рисков. "
                    + "Пагинация начинается с page=0, размер задаёт сервер. "
                    + "Получите accessToken через /api/v1/auth/login и укажите его в Authorize. "
                    + "Чат возвращает SSE-события token, done и error."))
            .components(new Components().addSecuritySchemes(BEARER,
                new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
            .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }

    /** Операции регистрации и входа не требуют токена. */
    @Bean
    OperationCustomizer publicAuthOperations() {
        return (operation, handler) -> {
            if (handler.getBeanType().getSimpleName().equals("AuthController")) {
                operation.setSecurity(List.of());
            }
            return operation;
        };
    }
}
