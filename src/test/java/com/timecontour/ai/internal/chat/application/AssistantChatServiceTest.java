package com.timecontour.ai.internal.chat.application;

import com.timecontour.ai.internal.chat.api.ChatTurn;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AssistantChatServiceTest {
    @Test
    void trimsWholeExchangesWithoutLosingTheQuestion() {
        var question = new ChatTurn("user", "a".repeat(4000));
        var answer = new ChatTurn("assistant", "b".repeat(4000));
        var messages = AssistantChatService.context(List.of(question, answer, question, answer,
                new ChatTurn("user", "Что дальше?")));
        assertEquals(3, messages.size());
        assertEquals("Что дальше?", messages.getLast().getText());
        assertThrows(ResponseStatusException.class, () -> AssistantChatService.context(List.of(answer)));
    }
}
