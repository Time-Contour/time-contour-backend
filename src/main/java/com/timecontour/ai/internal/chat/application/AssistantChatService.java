package com.timecontour.ai.internal.chat.application;

import com.timecontour.ai.internal.chat.api.AssistantChatRequest;
import com.timecontour.ai.internal.chat.api.ChatTurn;
import com.timecontour.ai.internal.NetworkGuard;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;

@Service
public class AssistantChatService {
    private final AssistantChatProvider provider;

    public AssistantChatService(AssistantChatProvider provider) {
        this.provider = provider;
    }

    public Flux<String> stream(AssistantChatRequest request) {
        NetworkGuard.check();
        var messages = context(request.messages());
        return Flux.deferContextual(context -> {
            if (context.hasKey(org.springframework.transaction.reactive.TransactionContext.class)) {
                throw new IllegalStateException("Нельзя подписаться на AI-поток внутри транзакции");
            }
            NetworkGuard.check();
            return provider.stream(messages);
        });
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
