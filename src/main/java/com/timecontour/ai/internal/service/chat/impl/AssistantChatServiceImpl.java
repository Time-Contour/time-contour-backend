package com.timecontour.ai.internal.service.chat.impl;

import com.timecontour.ai.internal.NetworkGuard;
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

    public AssistantChatServiceImpl(AssistantChatProvider assistantChatProvider) {
        this.assistantChatProvider = assistantChatProvider;
    }

    /**
     * Передаёт ответ ассистента потоком через настроенный провайдер.
     */
    public Flux<String> stream(AssistantChatRequest request) {
        NetworkGuard.check();
        List<Message> messages = context(request.messages());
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
     * Формирует проверенный контекст ограниченного размера для AI-провайдера.
     */
    public static List<Message> context(List<ChatTurn> turns) {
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
}
