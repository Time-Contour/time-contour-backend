package com.timecontour.ai.internal.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.timecontour.ai.internal.config.ChatRequestLimits;
import com.timecontour.ai.internal.dto.AssistantChatRequest;
import com.timecontour.ai.internal.dto.ChatPayload;
import com.timecontour.ai.internal.service.chat.ChatStreamService;
import jakarta.validation.Valid;

import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

@Tag(name = "AI-ассистент")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/assistant")
public class AssistantController {
    private final ChatStreamService chatStreamService;

    /**
     * Принимает запрос к ассистенту и возвращает поток событий SSE.
     */
    @Operation(summary = "Принимает запрос к ассистенту и возвращает поток событий SSE")
    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<ChatPayload>> chat(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
                                                   @Valid @RequestBody AssistantChatRequest request) {
        return chatStreamService.stream(userId, request)
            .map(event -> ServerSentEvent.builder(new ChatPayload(event.text())).event(event.type()).build());
    }

    /**
     * Преобразует ошибки проверки запроса к ассистенту в понятный клиенту HTTP-ответ.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail invalidMessage() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
            "Сообщения не должны быть пустыми или длиннее %d символов. В запросе допускается до %d сообщений."
                .formatted(ChatRequestLimits.MAX_MESSAGE_CHARACTERS, ChatRequestLimits.MAX_MESSAGES));
    }
}
