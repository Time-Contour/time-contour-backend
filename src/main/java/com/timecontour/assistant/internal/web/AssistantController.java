package com.timecontour.assistant.internal.web;

import com.timecontour.assistant.api.AssistantChatRequest;
import com.timecontour.assistant.internal.application.AssistantChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import java.util.UUID;

@RestController
@ConditionalOnBean(AssistantChatService.class)
@RequiredArgsConstructor
@RequestMapping("/api/v1/assistant")
public class AssistantController {
    private final AssistantChatService assistantChatService;

    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> chat(@AuthenticationPrincipal UUID userId,
                                               @Valid @RequestBody AssistantChatRequest request) {
        return assistantChatService.stream(request)
                .map(token -> ServerSentEvent.builder(token).event("token").build())
                .onErrorResume(error -> Flux.just(ServerSentEvent.<String>builder(
                        "Не удалось получить ответ AI-ассистента. Повторите попытку позже."
                ).event("error").build()));
    }
}