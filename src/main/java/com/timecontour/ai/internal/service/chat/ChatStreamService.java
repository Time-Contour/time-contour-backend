package com.timecontour.ai.internal.service.chat;

import com.timecontour.ai.internal.dto.AssistantChatRequest;
import com.timecontour.ai.internal.dto.ChatEvent;

import java.util.UUID;

import reactor.core.publisher.Flux;

public interface ChatStreamService {
    /**
     * Передаёт ответ ассистента потоком через настроенный провайдер.
     */
    Flux<ChatEvent> stream(UUID userId, AssistantChatRequest request);
}
