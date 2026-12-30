package com.timecontour.identity.internal.repository;

import org.springframework.data.domain.Page;
import com.timecontour.identity.api.Person;
import com.timecontour.identity.internal.entity.User;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;

public interface UserRepository extends JpaRepository<User, UUID> {
    /**
     * Проверяет наличие записи с указанным адресом электронной почты.
     */
    boolean existsByEmail(String email);

    /**
     * Проверяет, занят ли адрес электронной почты другой учётной записью.
     */
    boolean existsByEmailAndIdNot(String email, UUID id);

    /**
     * Проверяет наличие роли администратора у пользователя.
     */
    @Query("select count(r)>0 from UserRole r where r.user.id=:id and r.name=com.timecontour.identity.internal.entity.RoleName.ADMIN")
    boolean isAdmin(UUID id);

    /**
     * Загружает сведения о пользователях по набору идентификаторов.
     */
    @Query("select new com.timecontour.identity.api.Person(u.id, concat(u.firstName, ' ', u.lastName), u.email) from User u where u.id in :ids")
    List<Person> people(Collection<UUID> ids);

    /**
     * Возвращает страницу результатов поиска пользователей с ограниченным размером.
     */
    @Query("""
        select new com.timecontour.identity.api.Person(u.id, concat(u.firstName, ' ', u.lastName), u.email)
        from User u where locate(:q, lower(concat(u.firstName,' ',u.lastName,' ',u.firstName)))>0
            or locate(:q, u.email)>0 order by u.createdAt desc, u.id desc
        """)
    Page<Person> search(String q, Pageable page);

    /**
     * Загружает сущность вместе со связями, необходимыми для аутентификации.
     */
    @EntityGraph(attributePaths = {"credentials", "roles"})
    Optional<User> findWithCredentialsAndRolesById(UUID id);

    /**
     * Находит записи по адресу электронной почты.
     */
    @EntityGraph(attributePaths = {"credentials", "roles"})
    Optional<User> findByEmail(String email);

}
