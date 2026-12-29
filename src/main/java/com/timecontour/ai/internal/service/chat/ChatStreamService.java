package com.timecontour.ai.internal.service.chat;

import com.timecontour.ai.internal.dto.AssistantChatRequest;
import com.timecontour.ai.internal.dto.ChatEvent;
import java.util.UUID;
import reactor.core.publisher.Flux;

public interface ChatStreamService {
    /**
     * Streams the assistant response using the configured chat provider.
     */
    Flux<ChatEvent> stream(UUID userId, AssistantChatRequest request);
}
