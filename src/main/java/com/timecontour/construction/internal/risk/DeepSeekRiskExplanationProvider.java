package com.timecontour.construction.internal.risk;

import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SpecificationVersion;
import com.timecontour.construction.internal.dto.ConstructionDtos.RecommendedAction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@Profile("prod")
public class DeepSeekRiskExplanationProvider implements RiskExplanationProvider {

    private static final String SCHEMA_ID = "https://time-contour.local/schemas/risk-insight.json";
    private static final String SCHEMA = """
            {
              "$schema": "https://json-schema.org/draft/2020-12/schema",
              "$id": "https://time-contour.local/schemas/risk-insight.json",
              "type": "object",
              "additionalProperties": false,
              "required": ["summary", "causes", "recommendedActions"],
              "properties": {
                "summary": {"type": "string", "minLength": 1, "maxLength": 500},
                "causes": {
                  "type": "array", "maxItems": 5,
                  "items": {"type": "string", "minLength": 1, "maxLength": 240}
                },
                "recommendedActions": {
                  "type": "array", "minItems": 1, "maxItems": 5,
                  "items": {
                    "type": "object",
                    "additionalProperties": false,
                    "required": ["title", "reason", "responsibleRole", "dueInDays"],
                    "properties": {
                      "title": {"type": "string", "minLength": 1, "maxLength": 120},
                      "reason": {"type": "string", "minLength": 1, "maxLength": 240},
                      "responsibleRole": {
                        "type": "string",
                        "enum": ["PROJECT_MANAGER", "FOREMAN", "BRIGADIER", "DEPARTMENT_HEAD", "DEPARTMENT_MEMBER"]
                      },
                      "dueInDays": {"type": "integer", "minimum": 0, "maximum": 30}
                    }
                  }
                }
              }
            }
            """;

    private static final String SYSTEM_PROMPT = """
            Ты — аналитик рисков строительного проекта.
            Числовой прогноз уже рассчитан backend. Не пересчитывай и не изменяй даты, объёмы,
            темпы или количество дней. Не выдавай уровень риска за статистическую вероятность.
            Объясни только причины, опираясь на переданные факты, и предложи конкретные действия.
            Не придумывай людей, контакты, даты и события. Не назначай задачу автоматически.
            Верни только JSON-объект по заданной схеме, без Markdown и пояснений вне JSON.
            """;

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final Clock clock;
    private final URI endpoint;
    private final String apiKey;
    private final String model;
    private final Duration requestTimeout;
    private final Schema schema;

    public DeepSeekRiskExplanationProvider(
            ObjectMapper objectMapper,
            Clock clock,
            @Value("${app.ai.deepseek.base-url:https://api.deepseek.com}") String baseUrl,
            @Value("${app.ai.deepseek.api-key}") String apiKey,
            @Value("${app.ai.deepseek.model:deepseek-flash}") String model,
            @Value("${app.ai.deepseek.request-timeout:PT25S}") Duration requestTimeout
    ) {
        this.objectMapper = objectMapper;
        this.clock = clock;
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("Для профиля prod необходимо задать переменную DEEPSEEK_API_KEY.");
        }
        this.apiKey = apiKey;
        this.model = model;
        this.requestTimeout = requestTimeout;
        this.endpoint = URI.create(baseUrl.replaceAll("/+$", "") + "/chat/completions");
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        SchemaRegistry registry = SchemaRegistry.withDefaultDialect(
                SpecificationVersion.DRAFT_2020_12,
                builder -> builder.schemas(Map.of(SCHEMA_ID, SCHEMA))
        );
        this.schema = registry.getSchema(SchemaLocation.of(SCHEMA_ID));
    }

    @Override
    public RiskInsight explain(RiskContext context) {
        try {
            Map<String, Object> requestBody = Map.of(
                    "model", model,
                    "messages", List.of(
                            Map.of("role", "system", "content", SYSTEM_PROMPT),
                            Map.of("role", "user", "content", objectMapper.writeValueAsString(context))
                    ),
                    "response_format", Map.of("type", "json_object"),
                    "temperature", 0.1,
                    "max_tokens", 1100
            );

            HttpRequest request = HttpRequest.newBuilder(endpoint)
                    .timeout(requestTimeout)
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(requestBody)))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("DeepSeek вернул HTTP " + response.statusCode());
            }

            DeepSeekResponse payload = objectMapper.readValue(response.body(), DeepSeekResponse.class);
            if (payload.choices() == null || payload.choices().isEmpty()
                    || payload.choices().getFirst().message() == null
                    || payload.choices().getFirst().message().content() == null) {
                throw new IllegalStateException("DeepSeek вернул пустой ответ.");
            }

            String content = payload.choices().getFirst().message().content();
            List<Error> errors = schema.validate(content, InputFormat.JSON);
            if (!errors.isEmpty()) {
                throw new IllegalStateException("Ответ DeepSeek не прошёл JSON Schema: " + errors);
            }

            InsightPayload insight = objectMapper.readValue(content, InsightPayload.class);
            List<RecommendedAction> actions = insight.recommendedActions().stream()
                    .map(action -> new RecommendedAction(action.title(), action.reason(),
                            action.responsibleRole(), action.dueInDays()))
                    .toList();
            return new RiskInsight(insight.summary(), insight.causes(), actions, "DEEPSEEK", Instant.now(clock));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Запрос к DeepSeek был прерван.", exception);
        } catch (IOException | RuntimeException exception) {
            log.warn("DeepSeek risk explanation failed; deterministic fallback will be used.", exception);
            throw new IllegalStateException("Не удалось получить AI-объяснение риска.", exception);
        }
    }

    private record DeepSeekResponse(List<Choice> choices) {}
    private record Choice(Message message) {}
    private record Message(String content) {}
    private record InsightPayload(String summary, List<String> causes, List<ActionPayload> recommendedActions) {}
    private record ActionPayload(String title, String reason, String responsibleRole, int dueInDays) {}
}
