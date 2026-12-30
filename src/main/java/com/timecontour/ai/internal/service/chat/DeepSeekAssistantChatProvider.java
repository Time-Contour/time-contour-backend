package com.timecontour.ai.internal.service.chat;

import com.timecontour.ai.internal.NetworkGuard;

import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

@Component
@Profile("prod")
class DeepSeekAssistantChatProvider implements AssistantChatProvider {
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

    /**
     * Создаёт клиент потокового чата на основе настроенного построителя.
     */
    DeepSeekAssistantChatProvider(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    /**
     * Передаёт ответ ассистента потоком через настроенный провайдер.
     */
    public Flux<String> stream(List<Message> messages) {
        NetworkGuard.check();
        return Flux.defer(() -> {
            NetworkGuard.check();
            return chatClient.prompt()
                .system(SYSTEM_PROMPT)
                .messages(messages)
                .stream()
                .content();
        });
    }

}
