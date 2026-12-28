package com.timecontour.assistant.internal.application;

import com.timecontour.assistant.api.AssistantChatRequest;
import com.timecontour.assistant.api.ChatTurn;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
@ConditionalOnProperty(prefix = "spring.ai.model", name = "chat", havingValue = "deepseek")
public class AssistantChatService {
    private static final String SYSTEM_PROMPT = """
            Ты — AI-ассистент системы «Контур сроков», предназначенной для управления строительным проектом.
            Отвечай на русском языке, кратко и предметно. Помогай разбираться в сроках, зависимостях,
            отчётах, рисках, готовности работ и задачах отделов.
            Не выдумывай факты о проекте: в этой версии тебе передаётся только история диалога,
            а не актуальные данные из базы. Если для ответа нужны данные проекта, попроси пользователя
            открыть соответствующий раздел или предоставить цифры.
            Не выдавай рекомендации за команды системе и не изменяй данные проекта.
            """;

    private final ChatClient chatClient;

    public AssistantChatService(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    public Flux<String> stream(AssistantChatRequest request) {
        String transcript = request.messages().stream()
                .map(this::formatTurn)
                .collect(Collectors.joining("\n"));
        if (transcript.length() > 16000) {
            throw new AssistantRequestTooLargeException();
        }
        return chatClient.prompt()
                .system(SYSTEM_PROMPT)
                .user(transcript)
                .stream()
                .content();
    }

    private String formatTurn(ChatTurn turn) {
        String role = turn.role().toLowerCase(Locale.ROOT);
        if (!role.equals("user") && !role.equals("assistant")) {
            throw new IllegalArgumentException("Допустимы только роли user и assistant.");
        }
        return (role.equals("user") ? "Пользователь: " : "Ассистент: ") + turn.content();
    }
}