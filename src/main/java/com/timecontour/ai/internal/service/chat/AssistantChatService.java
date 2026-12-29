package com.timecontour.ai.internal.service.chat;

import com.timecontour.ai.internal.dto.AssistantChatRequest;
import reactor.core.publisher.Flux;

public interface AssistantChatService {
    /**
     * Передаёт проверенный диалог потоком, не удерживая транзакцию базы данных.
     */
    Flux<String> stream(AssistantChatRequest request);
}
