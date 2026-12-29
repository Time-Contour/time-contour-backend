package com.timecontour.ai.internal.controller;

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

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/assistant")
public class AssistantController {
    private final ChatStreamService chat;

    /**
     * Accepts an assistant request and returns its server-sent events.
     */
    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<ChatPayload>> chat(@AuthenticationPrincipal UUID userId,
                                                   @Valid @RequestBody AssistantChatRequest request) {
        return chat.stream(userId, request)
            .map(event -> ServerSentEvent.builder(new ChatPayload(event.text())).event(event.type()).build());
    }

    /**
     * Converts assistant validation failures into a client-readable HTTP problem.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail invalidMessage() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
            "Сообщения не должны быть пустыми или длиннее 4000 символов. В запросе допускается до 20 сообщений.");
    }
}
