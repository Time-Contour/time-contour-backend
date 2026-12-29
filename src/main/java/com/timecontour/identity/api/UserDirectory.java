package com.timecontour.identity.api;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface UserDirectory {
    /**
     * Проверяет наличие глобальной роли администратора у пользователя.
     */
    boolean admin(UUID id);

    /**
     * Проверяет наличие ресурса в заданной области.
     */
    boolean exists(UUID id);

    /**
     * Загружает сведения о пользователях по набору идентификаторов.
     */
    List<Person> people(Collection<UUID> ids);

    /**
     * Возвращает страницу результатов поиска пользователей с ограниченным размером.
     */
    List<Person> search(String query, int page);
}
