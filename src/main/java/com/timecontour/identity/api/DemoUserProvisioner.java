package com.timecontour.identity.api;

import java.util.UUID;

/**
 * Контракт создания демонстрационных пользователей, доступный только в локальном режиме.
 */
public interface DemoUserProvisioner {
    /**
     * Создаёт демонстрационную учётную запись, если она ещё не существует.
     */
    UUID ensureDemoUser(String email, String firstName, String lastName, String password);
}
