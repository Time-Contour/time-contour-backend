package com.timecontour.identity.internal.service;

import com.timecontour.shared.PageResult;
import com.timecontour.shared.Pagination;
import com.timecontour.identity.api.Person;
import com.timecontour.identity.api.UserDirectory;
import com.timecontour.identity.internal.repository.UserRepository;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class UserDirectoryAdapter implements UserDirectory {
    private final UserRepository userRepository;

    private final Pagination pagination;

    /**
     * Проверяет наличие глобальной роли администратора у пользователя.
     */
    public boolean admin(UUID id) {
        return userRepository.isAdmin(id);
    }

    /**
     * Проверяет существование учётной записи по идентификатору.
     */
    public boolean exists(UUID id) {
        return userRepository.existsById(id);
    }

    /**
     * Загружает сведения о пользователях по набору идентификаторов.
     */
    public List<Person> people(Collection<UUID> ids) {
        return userRepository.people(ids);
    }

    /**
     * Возвращает страницу результатов поиска пользователей с ограниченным размером.
     */
    public PageResult<Person> search(String query, int page) {
        return PageResult.from(userRepository.search(query.strip().toLowerCase(Locale.ROOT), pagination.request(page)));
    }
}
