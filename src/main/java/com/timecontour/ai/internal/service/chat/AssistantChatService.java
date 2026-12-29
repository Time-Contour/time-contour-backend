package com.timecontour.ai.internal.service.chat;

import com.timecontour.ai.internal.dto.AssistantChatRequest;
import reactor.core.publisher.Flux;

public interface AssistantChatService {
    /**
     * Streams a validated conversation without holding a database transaction.
     */
    Flux<String> stream(AssistantChatRequest request);
}
