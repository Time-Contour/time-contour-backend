package com.timecontour.identity.internal.config;

/**
 * Требования к паролю и ограничение алгоритма BCrypt в байтах UTF-8.
 */
public final class PasswordLimits {
    public static final int MIN_CHARACTERS = 12;

    public static final int MAX_UTF8_BYTES = 72;

    /**
     * Запрещает создание экземпляра класса ограничений паролей.
     */
    private PasswordLimits() {
    }
}
