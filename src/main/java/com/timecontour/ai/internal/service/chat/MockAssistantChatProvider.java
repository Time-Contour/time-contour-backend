package com.timecontour.ai.internal.service.chat;

import java.util.List;
import org.springframework.ai.chat.messages.Message;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

@Component
@Profile("local")
class MockAssistantChatProvider implements AssistantChatProvider {
    /**
     * Streams the assistant response using the configured chat provider.
     */
    public Flux<String> stream(List<Message> messages) {
        return Flux.just("LOCAL_MOCK · Демонстрационный ответ. ",
            "Сравните остаток работ с темпом за последние смены. ",
            "Проверьте сроки поставки и комментарии по связанным задачам.");
    }
}
