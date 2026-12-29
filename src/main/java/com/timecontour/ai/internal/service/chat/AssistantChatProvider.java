package com.timecontour.ai.internal.service.chat;

import java.util.List;
import org.springframework.ai.chat.messages.Message;
import reactor.core.publisher.Flux;

public interface AssistantChatProvider {
    /**
     * Streams the assistant response using the configured chat provider.
     */
    Flux<String> stream(List<Message> messages);
}
