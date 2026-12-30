package com.timecontour.ai.internal.service.chat;

import com.timecontour.ai.internal.dto.ChatTurn;
import com.timecontour.ai.internal.service.chat.impl.AssistantChatServiceImpl;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.Message;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

class AssistantChatServiceTest {
    /**
     * Проверяет, что ограничение контекста отбрасывает целые пары реплик, сохраняя последний вопрос.
     */
    @Test
    void trimsWholeExchangesWithoutLosingTheQuestion() {
        ChatTurn question = new ChatTurn("user", "a".repeat(4000));
        ChatTurn answer = new ChatTurn("assistant", "b".repeat(4000));
        List<Message> messages = AssistantChatServiceImpl.context(List.of(question, answer, question, answer,
            new ChatTurn("user", "Что дальше?")), 16000);
        assertEquals(3, messages.size());
        assertEquals(1, AssistantChatServiceImpl.context(List.of(question, answer, new ChatTurn("user", "Вопрос")), 4000).size());
        assertEquals("Что дальше?", messages.getLast().getText());
        assertThrows(ResponseStatusException.class, () -> AssistantChatServiceImpl.context(List.of(answer), 16000));
    }
}
