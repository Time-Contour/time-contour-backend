package com.timecontour.ai.internal.service.chat.impl;

import com.timecontour.ai.internal.NetworkGuard;
import com.timecontour.ai.internal.config.AssistantProperties;
import com.timecontour.ai.internal.dto.AssistantChatRequest;
import com.timecontour.ai.internal.dto.ChatTurn;
import com.timecontour.ai.internal.service.chat.AssistantChatProvider;
import com.timecontour.ai.internal.service.chat.AssistantChatService;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.reactive.TransactionContext;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;

@Service
public class AssistantChatServiceImpl implements AssistantChatService {
    private final AssistantChatProvider assistantChatProvider;

    private final AssistantProperties assistantProperties;

    /**
     * Инициализирует сервис чата выбранным AI-провайдером и ограничениями диалога.
     */
    public AssistantChatServiceImpl(AssistantChatProvider assistantChatProvider, AssistantProperties assistantProperties) {
        this.assistantChatProvider = assistantChatProvider;
        this.assistantProperties = assistantProperties;
    }

    /**
     * Передаёт ответ ассистента потоком через настроенный провайдер.
     */
    public Flux<String> stream(AssistantChatRequest request) {
        NetworkGuard.check();
        List<Message> messages = context(request.messages(), assistantProperties.contextMaxCharacters());
        return Flux.deferContextual(context -> {
            if (context.hasKey(TransactionContext.class)) {
                throw new IllegalStateException("Нельзя подписаться на AI-поток внутри транзакции");
            }
            NetworkGuard.check();
            return assistantChatProvider.stream(messages);
        });
    }

    // Сохраняем последний вопрос и столько полных пар вопрос–ответ, сколько помещается в контекстное окно.

    /**
     * Формирует контекст диалога в пределах заданного числа символов, сохраняя последний вопрос и полные пары предыдущих реплик.
     *
     * @param turns история диалога
     * @param maxContextCharacters максимально допустимый размер контекста в символах
     * @return сообщения для передачи AI-провайдеру
     */
    public static List<Message> context(List<ChatTurn> turns, int maxContextCharacters) {
        validateTurns(turns);
        int last = turns.size() - 1;
        List<Message> messages = new ArrayList<>();
        messages.add(new UserMessage(turns.get(last).content()));
        int remaining = maxContextCharacters - turns.get(last).content().length();
        for (int i = last - 1; i > 0; i -= 2) {
            ChatTurn question = turns.get(i - 1);
            ChatTurn answer = turns.get(i);
            if (!"user".equals(question.role()) || !"assistant".equals(answer.role())) {
                break;
            }
            remaining -= question.content().length() + answer.content().length();
            if (remaining < 0) {
                break;
            }
            messages.addFirst(new AssistantMessage(answer.content()));
            messages.addFirst(new UserMessage(question.content()));
        }
        return messages;
    }

    /**
     * Проверяет структуру запроса до резервирования квоты.
     */
    @Override
    public void validate(AssistantChatRequest request) {
        NetworkGuard.check();
        validateTurns(request.messages());
    }

    /**
     * Проверяет, что история не пуста и заканчивается вопросом пользователя.
     */
    private static void validateTurns(List<ChatTurn> turns) {
        if (turns == null || turns.isEmpty() || !"user".equals(turns.getLast().role())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Завершите запрос вопросом пользователя.");
        }
    }
}
