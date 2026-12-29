package com.timecontour.ai.internal.service.chat.impl;

import com.timecontour.ai.internal.dto.AssistantChatRequest;
import com.timecontour.ai.internal.dto.ChatEvent;
import com.timecontour.ai.internal.service.GenerationQuota;
import com.timecontour.ai.internal.service.chat.AssistantChatService;
import com.timecontour.ai.internal.service.chat.ChatStreamService;
import java.time.Duration;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatStreamServiceImpl implements ChatStreamService {
    private final AssistantChatService assistantChatService;
    private final GenerationQuota generationQuota;

    /**
     * Передаёт ответ ассистента потоком через настроенный провайдер.
     */
    public Flux<ChatEvent> stream(UUID userId, AssistantChatRequest request) {
        Flux<String> tokens = assistantChatService.stream(request);
        LocalDate day = generationQuota.reserve(userId);
        AtomicBoolean started = new AtomicBoolean();
        return tokens.takeUntilOther(Mono.delay(Duration.ofSeconds(165))
                .flatMap(ignored -> Mono.error(new TimeoutException())))
            .map(token -> {
                if (!token.isBlank()) {
                    started.set(true);
                }
                return new ChatEvent("token", token);
            })
            .concatWith(Mono.defer(() -> started.get()
                ? Mono.just(new ChatEvent("done", "ok"))
                : Mono.error(new IllegalStateException("Empty AI response"))))
            .onErrorResume(error -> {
                log.warn("Chat provider failed ({})", error.getClass().getSimpleName());
                ChatEvent failure = new ChatEvent("error", "generation_failed");
                if (started.get()) {
                    return Mono.just(failure);
                }
                return Mono.fromRunnable(() -> generationQuota.refund(userId, day))
                    .subscribeOn(Schedulers.boundedElastic())
                    .thenReturn(failure);
            });
    }
}
