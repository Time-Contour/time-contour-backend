package com.timecontour.ai.internal.service.chat;

import org.springframework.ai.chat.messages.Message;
import reactor.core.publisher.Flux;
import java.util.List;

public interface AssistantChatProvider {
    Flux<String> stream(List<Message> messages);
}
