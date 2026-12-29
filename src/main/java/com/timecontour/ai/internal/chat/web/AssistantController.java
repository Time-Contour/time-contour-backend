package com.timecontour.ai.internal.chat.web;

import com.timecontour.ai.internal.chat.api.AssistantChatRequest;
import com.timecontour.ai.internal.chat.application.ChatStreamService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/assistant")
public class AssistantController {
    private final ChatStreamService chat;

    public record Payload(String text) {}

    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<Payload>> chat(@AuthenticationPrincipal UUID userId,
                                               @Valid @RequestBody AssistantChatRequest request) {
        return chat.stream(userId, request)
                .map(event -> ServerSentEvent.builder(new Payload(event.text())).event(event.type()).build());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail invalidMessage() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Сообщения не должны быть пустыми или длиннее 4000 символов. В запросе допускается до 20 сообщений.");
    }
}
