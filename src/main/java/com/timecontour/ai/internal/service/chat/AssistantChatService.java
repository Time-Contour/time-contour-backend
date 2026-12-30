package com.timecontour.ai.internal.service.chat;

import com.timecontour.ai.internal.dto.AssistantChatRequest;
import reactor.core.publisher.Flux;

public interface AssistantChatService {
    /**
     * Проверяет запрос без вызова AI-провайдера.
     */
    void validate(AssistantChatRequest request);

    /**
     * Передаёт проверенный диалог потоком, не удерживая транзакцию базы данных.
     */
    Flux<String> stream(AssistantChatRequest request);
}
