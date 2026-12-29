package com.timecontour.ai.internal.chat.application;

import com.timecontour.ai.internal.chat.api.AssistantChatRequest;
import com.timecontour.ai.internal.quota.GenerationQuota;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatStreamService {
    private final AssistantChatService chat;
    private final GenerationQuota quota;

    public record ChatEvent(String type, String text) {}

    public Flux<ChatEvent> stream(UUID userId, AssistantChatRequest request) {
        var tokens = chat.stream(request);
        var day = quota.reserve(userId);
        var started = new AtomicBoolean();
        return tokens.takeUntilOther(Mono.delay(Duration.ofSeconds(165))
                        .flatMap(ignored -> Mono.error(new TimeoutException())))
                .map(token -> {
                    if (!token.isBlank()) started.set(true);
                    return new ChatEvent("token", token);
                })
                .concatWith(Mono.defer(() -> started.get()
                        ? Mono.just(new ChatEvent("done", "ok"))
                        : Mono.error(new IllegalStateException("Empty AI response"))))
                .onErrorResume(error -> {
                    log.warn("Chat provider failed ({})", error.getClass().getSimpleName());
                    var failure = new ChatEvent("error", "generation_failed");
                    if (started.get()) return Mono.just(failure);
                    return Mono.fromRunnable(() -> quota.refund(userId, day))
                            .subscribeOn(Schedulers.boundedElastic())
                            .thenReturn(failure);
                });
    }
}
