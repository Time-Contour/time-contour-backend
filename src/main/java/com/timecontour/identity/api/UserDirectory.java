package com.timecontour.identity.api;

import com.timecontour.shared.PageResult;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface UserDirectory {
    /**
     * Проверяет наличие глобальной роли администратора у пользователя.
     */
    boolean admin(UUID id);

    /**
     * Проверяет существование учётной записи по идентификатору.
     */
    boolean exists(UUID id);

    /**
     * Загружает сведения о пользователях по набору идентификаторов.
     */
    List<Person> people(Collection<UUID> ids);

    /**
     * Возвращает страницу результатов поиска пользователей с ограниченным размером.
     */
    PageResult<Person> search(String query, int page);
}
