package com.timecontour.construction.internal.infrastructure.ai.deepseek;

import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SpecificationVersion;
import com.timecontour.construction.internal.application.port.out.RiskExplanationProvider;
import com.timecontour.construction.internal.risk.RiskContext;
import com.timecontour.construction.internal.risk.RiskInsight;
import com.timecontour.construction.internal.risk.RiskRecommendation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@Profile("prod")
public class DeepSeekRiskExplanationProvider implements RiskExplanationProvider {

    private static final String SCHEMA_ID = "https://time-contour.local/schemas/risk-insight.json";
    private static final String SCHEMA_DEFINITION = """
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

    private final DeepSeekChatClient chatClient;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final String apiKey;
    private final String model;
    private final Schema schema;

    public DeepSeekRiskExplanationProvider(
            DeepSeekChatClient chatClient,
            ObjectMapper objectMapper,
            Clock clock,
            @Value("${app.ai.deepseek.api-key:}") String apiKey,
            @Value("${app.ai.deepseek.model:deepseek-flash}") String model
    ) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("Для профиля prod необходимо задать переменную DEEPSEEK_API_KEY.");
        }
        this.chatClient = chatClient;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.apiKey = apiKey;
        this.model = model;
        SchemaRegistry registry = SchemaRegistry.withDefaultDialect(
                SpecificationVersion.DRAFT_2020_12,
                builder -> builder.schemas(Map.of(SCHEMA_ID, SCHEMA_DEFINITION))
        );
        this.schema = registry.getSchema(SchemaLocation.of(SCHEMA_ID));
    }

    @Override
    public RiskInsight explain(RiskContext context) {
        try {
            DeepSeekChatRequest request = new DeepSeekChatRequest(
                    model,
                    List.of(
                            new DeepSeekChatMessage("system", SYSTEM_PROMPT),
                            new DeepSeekChatMessage("user", objectMapper.writeValueAsString(context))
                    ),
                    new DeepSeekResponseFormat("json_object"),
                    0.1,
                    1100
            );

            DeepSeekChatResponse response = chatClient.createChatCompletion("Bearer " + apiKey, request);
            if (response == null || response.choices() == null || response.choices().isEmpty()
                    || response.choices().getFirst().message() == null
                    || response.choices().getFirst().message().content() == null
                    || response.choices().getFirst().message().content().isBlank()) {
                throw new IllegalStateException("DeepSeek вернул пустой ответ.");
            }

            String content = response.choices().getFirst().message().content();
            List<Error> validationErrors = schema.validate(content, InputFormat.JSON);
            if (!validationErrors.isEmpty()) {
                throw new IllegalStateException("Ответ DeepSeek не прошёл JSON Schema: " + validationErrors);
            }

            DeepSeekInsightPayload insight = objectMapper.readValue(content, DeepSeekInsightPayload.class);
            if (insight.causes() == null || insight.recommendedActions() == null) {
                throw new IllegalStateException("Ответ DeepSeek не содержит обязательные списки причин и действий.");
            }

            List<RiskRecommendation> recommendations = insight.recommendedActions().stream()
                    .map(action -> new RiskRecommendation(
                            action.title(),
                            action.reason(),
                            action.responsibleRole(),
                            action.dueInDays()
                    ))
                    .toList();

            return new RiskInsight(
                    insight.summary(),
                    List.copyOf(insight.causes()),
                    recommendations,
                    "DEEPSEEK",
                    Instant.now(clock)
            );
        } catch (RuntimeException exception) {
            log.warn("DeepSeek risk explanation failed; deterministic fallback will be used.", exception);
            throw new IllegalStateException("Не удалось получить AI-объяснение риска.", exception);
        }
    }
}
