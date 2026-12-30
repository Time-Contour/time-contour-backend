package com.timecontour.identity;

import com.timecontour.identity.internal.entity.RoleName;
import com.timecontour.identity.internal.entity.User;
import com.timecontour.identity.internal.entity.UserCredentials;
import com.timecontour.identity.internal.repository.UserRepository;
import jakarta.persistence.OptimisticLockException;

import java.util.Set;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest(
    showSql = false,
    properties = {
        "spring.liquibase.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.generate_statistics=true"
    }
)
class UserRepositoryTests {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private UserRepository userRepository;

    /**
     * Проверяет сохранение пользователя вместе с его учётными данными и системными ролями.
     */
    @Test
    void credentialsAndRoleAssignmentsPersistWithTheirUser() {
        User user = User.builder()
            .email("new@example.test")
            .firstName("Анна")
            .lastName("Иванова")
            .passwordHash("test-password-hash")
            .build();
        user.addRole(RoleName.ADMIN);
        entityManager.persistAndFlush(user);
        entityManager.clear();

        User loadedUser = userRepository.findWithCredentialsAndRolesById(user.getId()).orElseThrow();

        assertNotNull(loadedUser.getId());
        assertEquals(loadedUser.getId(), loadedUser.getCredentials().getId());
        assertEquals(loadedUser.getId(), loadedUser.getCredentials().getUser().getId());
        assertEquals("test-password-hash", loadedUser.getCredentials().getPasswordHash());
        assertEquals(Set.of("USER", "ADMIN"), loadedUser.getRoleNames());
        loadedUser.getRoles().forEach(role -> assertEquals(loadedUser.getId(), role.getUser().getId()));
    }

    /**
     * Проверяет загрузку учётных данных и ролей через граф сущностей без дополнительных SELECT.
     */
    @Test
    void entityGraphsLoadCredentialsAndRolesWithoutAdditionalSelects() {
        User firstUser = User.builder()
            .email("first@example.test")
            .firstName("Анна")
            .lastName("Иванова")
            .passwordHash("first-hash")
            .build();
        User secondUser = User.builder()
            .email("second@example.test")
            .firstName("Иван")
            .lastName("Иванов")
            .passwordHash("second-hash")
            .build();
        firstUser.addRole(RoleName.ADMIN);
        entityManager.persist(firstUser);
        entityManager.persist(secondUser);
        entityManager.flush();
        entityManager.clear();

        Statistics statistics = entityManager.getEntityManager()
            .getEntityManagerFactory()
            .unwrap(SessionFactory.class)
            .getStatistics();
        statistics.clear();

        User loadedFirstUser = userRepository.findWithCredentialsAndRolesById(firstUser.getId()).orElseThrow();
        assertEquals("first-hash", loadedFirstUser.getCredentials().getPasswordHash());
        assertEquals(Set.of("USER", "ADMIN"), loadedFirstUser.getRoleNames());
        assertEquals(1, statistics.getPrepareStatementCount());

        entityManager.clear();

        User loadedSecondUser = userRepository.findByEmail("second@example.test").orElseThrow();
        assertEquals("second-hash", loadedSecondUser.getCredentials().getPasswordHash());
        assertEquals(Set.of("USER"), loadedSecondUser.getRoleNames());
        assertEquals(2, statistics.getPrepareStatementCount());
    }

    /**
     * Проверяет отклонение устаревших обновлений пользователя оптимистической блокировкой.
     */
    @Test
    void staleUserUpdatesAreRejectedByOptimisticLocking() {
        User staleUser = User.builder()
            .email("version@example.test")
            .firstName("Анна")
            .lastName("Иванова")
            .passwordHash("test-hash")
            .build();
        entityManager.persistAndFlush(staleUser);
        entityManager.detach(staleUser);

        User currentUser = userRepository.findWithCredentialsAndRolesById(staleUser.getId()).orElseThrow();
        currentUser.updateProfile("Новое имя", currentUser.getLastName());
        entityManager.flush();
        entityManager.detach(currentUser);

        staleUser.updateProfile("Устаревшее имя", staleUser.getLastName());

        assertThrows(OptimisticLockException.class, () -> entityManager.merge(staleUser));
    }

    /**
     * Проверяет отклонение устаревшей версии учётных данных при смене пароля.
     */
    @Test
    void stalePasswordUpdatesAreRejectedByOptimisticLocking() {
        User user = User.builder()
            .email("password-version@example.test")
            .passwordHash("original-hash")
            .build();
        entityManager.persistAndFlush(user);
        UserCredentials staleCredentials = user.getCredentials();
        entityManager.clear();

        User currentUser = userRepository.findWithCredentialsAndRolesById(user.getId()).orElseThrow();
        currentUser.getCredentials().changePasswordHash("current-hash");
        entityManager.flush();
        entityManager.clear();

        staleCredentials.changePasswordHash("stale-hash");

        assertThrows(OptimisticLockException.class, () -> entityManager.merge(staleCredentials));
    }
}
