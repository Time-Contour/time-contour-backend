package com.timecontour.ai.internal.config;

/**
 * Неизменяемые ограничения формата HTTP-запроса ассистента.
 */
public final class ChatRequestLimits {
    public static final int MAX_MESSAGES = 20;

    public static final int MAX_MESSAGE_CHARACTERS = 4_000;

    /**
     * Запрещает создание экземпляра класса с ограничениями запросов.
     */
    private ChatRequestLimits() {
    }
}
