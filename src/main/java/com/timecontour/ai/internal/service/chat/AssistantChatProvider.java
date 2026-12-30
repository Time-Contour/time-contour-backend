package com.timecontour.ai.internal.service.chat;

import java.util.List;

import org.springframework.ai.chat.messages.Message;
import reactor.core.publisher.Flux;

public interface AssistantChatProvider {
    /**
     * Передаёт ответ ассистента потоком через настроенный провайдер.
     */
    Flux<String> stream(List<Message> messages);
}
