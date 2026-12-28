package com.timecontour.ai.internal.chat.application;

import com.timecontour.ai.internal.chat.api.AssistantChatRequest;
import com.timecontour.ai.internal.chat.api.ChatTurn;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;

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
        List<Message> messages = context(request.messages());
        return Flux.defer(() -> chatClient.prompt()
                .system(SYSTEM_PROMPT)
                .messages(messages)
                .stream()
                .content());
    }

    // Keep the latest question and as many complete exchanges as fit the context window.
    static List<Message> context(List<ChatTurn> turns) {
        int last = turns.size() - 1;
        if (!"user".equals(turns.get(last).role())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Завершите запрос вопросом пользователя.");
        }
        List<Message> messages = new ArrayList<>();
        messages.add(new UserMessage(turns.get(last).content()));
        int remaining = 16000 - turns.get(last).content().length();
        for (int i = last - 1; i > 0; i -= 2) {
            ChatTurn question = turns.get(i - 1);
            ChatTurn answer = turns.get(i);
            if (!"user".equals(question.role()) || !"assistant".equals(answer.role())) break;
            remaining -= question.content().length() + answer.content().length();
            if (remaining < 0) break;
            messages.addFirst(new AssistantMessage(answer.content()));
            messages.addFirst(new UserMessage(question.content()));
        }
        return messages;
    }
}
