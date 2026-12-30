package com.timecontour.identity;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.core.H2Database;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserEmailMigrationTests {

    /**
     * Проверяет сохранение данных и уникальность нормализованных адресов электронной почты после миграции.
     */
    @Test
    void migrationPreservesDataAndEnforcesUniqueNormalizedEmails() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:" + UUID.randomUUID());
             ClassLoaderResourceAccessor resources = new ClassLoaderResourceAccessor()) {
            try (Statement statement = connection.createStatement()) {
                // H2 имитирует прежний индекс по выражению с помощью вычисляемого столбца.
                statement.execute("""
                    CREATE TABLE users (
                        id BIGINT PRIMARY KEY,
                        email VARCHAR(255) NOT NULL,
                        email_key VARCHAR(255) GENERATED ALWAYS AS (lower(trim(email)))
                    )
                    """);
                statement.execute("CREATE UNIQUE INDEX users_normalized_email_uq ON users(email_key)");
                statement.execute("INSERT INTO users (id, email) VALUES (1, 'kept@example.test')");
            }
            H2Database database = new H2Database();
            database.setConnection(new JdbcConnection(connection));
            try (liquibase.Liquibase liquibase = new Liquibase(
                "db/changelog/migrations/005-normalized-user-email.yaml", resources, database
            )) {
                liquibase.update(new Contexts(), new LabelExpression());

                try (Statement statement = connection.createStatement()) {
                    try (ResultSet rows = statement.executeQuery("SELECT id, email FROM users")) {
                        assertTrue(rows.next());
                        assertEquals(1L, rows.getLong("id"));
                        assertEquals("kept@example.test", rows.getString("email"));
                        assertFalse(rows.next());
                    }
                    SQLException duplicate = assertThrows(SQLException.class,
                        () -> statement.execute("INSERT INTO users (id, email) VALUES (2, 'kept@example.test')"));
                    assertEquals("23505", duplicate.getSQLState());
                    for (String email : new String[]{"Mixed@example.test", " leading@example.test", "trailing@example.test "}) {
                        SQLException unnormalized = assertThrows(SQLException.class,
                            () -> statement.execute("INSERT INTO users (id, email) VALUES (3, '" + email + "')"));
                        assertEquals("23513", unnormalized.getSQLState());
                    }
                    assertThrows(SQLException.class,
                        () -> statement.execute("UPDATE users SET email = 'UPPER@example.test' WHERE id = 1"));
                    statement.execute("INSERT INTO users (id, email) VALUES (4, 'new@example.test')");
                }
                try (ResultSet indexes = connection.getMetaData().getIndexInfo(null, null, "USERS", false, false)) {
                    while (indexes.next()) {
                        assertFalse("users_normalized_email_uq".equalsIgnoreCase(indexes.getString("INDEX_NAME")));
                    }
                }
            }
        }
    }
}
