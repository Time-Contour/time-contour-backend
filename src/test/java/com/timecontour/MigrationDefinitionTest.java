package com.timecontour;

import java.io.StringWriter;
import java.nio.file.Path;

import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.OfflineConnection;
import liquibase.database.core.PostgresDatabase;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Проверяет генерацию PostgreSQL DDL новых YAML-миграций без обращения к рабочей БД.
 */
class MigrationDefinitionTest {
    /**
     * Проверяет генерацию PostgreSQL DDL для новых миграций без подключения к рабочей БД.
     */
    @Test
    void newMigrationsGeneratePostgresSql(@TempDir Path tempDirectory) throws Exception {
        try (ClassLoaderResourceAccessor resources = new ClassLoaderResourceAccessor()) {
            for (String migration : new String[]{"011-shift-reports", "012-simplify-tasks", "013-project-ai-usage",
                "014-analysis-locks"}) {
                PostgresDatabase database = new PostgresDatabase();
                String historyFile = tempDirectory.resolve(migration + ".csv").toString().replace('\\', '/');
                database.setConnection(new OfflineConnection("offline:postgresql?version=17&changeLogFile=" + historyFile, resources));
                try (Liquibase liquibase = new Liquibase("db/changelog/migrations/" + migration + ".yaml", resources, database)) {
                    StringWriter sql = new StringWriter();
                    liquibase.update(new Contexts(), new LabelExpression(), sql);
                    String generated = sql.toString();
                    if (migration.equals("014-analysis-locks")) {
                        assertTrue(generated.contains("tasks ADD lock_version"), generated);
                        assertTrue(generated.contains("shift_reports ADD lock_version"), generated);
                        assertTrue(generated.contains("ai_risk ADD version"), generated);
                    }
                    assertTrue(generated.contains("ALTER TABLE") || generated.contains("CREATE TABLE"), generated);
                }
            }
        }
    }
}
