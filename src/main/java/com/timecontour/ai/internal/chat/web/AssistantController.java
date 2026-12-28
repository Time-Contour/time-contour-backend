package com.timecontour.ai.internal.chat.web;

import com.timecontour.ai.internal.chat.api.AssistantChatRequest;
import com.timecontour.ai.internal.chat.application.AssistantChatService;
import com.timecontour.ai.internal.quota.GenerationQuota;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@RestController
@ConditionalOnProperty(prefix = "spring.ai.model", name = "chat", havingValue = "deepseek")
@RequiredArgsConstructor
@RequestMapping("/api/v1/assistant")
public class AssistantController {
    private final AssistantChatService chat;
    private final GenerationQuota quota;

    public record Payload(String text) {}

    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<Payload>> chat(@AuthenticationPrincipal UUID userId,
                                               @Valid @RequestBody AssistantChatRequest request) {
        var tokens = chat.stream(request);
        var day = quota.reserve(userId);
        var started = new AtomicBoolean();
        // Keep spaces and embedded line breaks intact across SSE implementations.
        return tokens.takeUntilOther(Mono.delay(Duration.ofSeconds(165))
                        .flatMap(ignored -> Mono.error(new java.util.concurrent.TimeoutException())))
                .map(token -> {
                    if (!token.isBlank()) started.set(true);
                    return event("token", token);
                })
                .concatWith(Mono.defer(() -> started.get()
                        ? Mono.just(event("done", "ok"))
                        : Mono.error(new IllegalStateException("Empty AI response"))))
                .onErrorResume(error -> {
                    log.warn("Chat provider failed ({})", error.getClass().getSimpleName());
                    var failure = event("error", "generation_failed");
                    if (started.get()) return Mono.just(failure);
                    return Mono.fromRunnable(() -> quota.refund(userId, day))
                            .subscribeOn(Schedulers.boundedElastic())
                            .thenReturn(failure);
                });
    }

    private static ServerSentEvent<Payload> event(String type, String data) {
        return ServerSentEvent.builder(new Payload(data)).event(type).build();
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail invalidMessage() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Сообщения не должны быть пустыми или длиннее 4000 символов. В запросе допускается до 20 сообщений.");
    }
}
