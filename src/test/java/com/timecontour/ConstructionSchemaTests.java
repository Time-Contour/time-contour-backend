package com.timecontour;

import jakarta.persistence.EntityManager;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

import liquibase.changelog.ChangeSet;
import liquibase.database.core.PostgresDatabase;
import liquibase.database.jvm.JdbcConnection;
import liquibase.integration.spring.SpringLiquibase;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@EnabledIfEnvironmentVariable(named = "TC_MIGRATION_TEST", matches = "true")
@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:postgresql://localhost:5432/timecontour_ci",
    "spring.datasource.username=timecontour",
    "spring.datasource.password=password"
})
@ActiveProfiles("local")
class ConstructionSchemaTests {
    @Autowired
    private EntityManager em;

    @Autowired
    private javax.sql.DataSource dataSource;

    /**
     * Выполняет контрольный SQL-запрос и возвращает числовой результат.
     */
    private long count(String sql) {
        return ((Number) em.createNativeQuery(sql).getSingleResult()).longValue();
    }

    /**
     * Проверяет совместимость Liquibase с прежними авторами и путями уже применённых миграций.
     */
    @Test
    void existingInstallationRecognizesOldAuthorsAndSqlPaths() throws Exception {
        // Для имитации предыдущей версии изменяется только эта одноразовая база данных CI.
        try (Connection connection = dataSource.getConnection(); Statement stmt = connection.createStatement()) {
            Assertions.assertEquals(9, stmt.executeUpdate("""
                update databasechangelog set
                    author = case when id < '005' then 'includeAll' else 'timecontour' end,
                    filename = case when id < '005' or id = '009-project-tasks'
                                    then replace(filename, '.yaml', '.sql') else filename end,
                    id = case when id < '005' then 'raw' else id end
                where author = 'imareev' and id between '001' and '009-project-tasks'
                """));
        }
        SpringLiquibase update = new SpringLiquibase();
        update.setDataSource(dataSource);
        update.setChangeLog("classpath:db/changelog/db.changelog-master.yaml");
        update.afterPropertiesSet();
        Assertions.assertEquals(9, count(
            "select count(*) from databasechangelog where author='imareev' and exectype='MARK_RAN'"));
        migrationPreservesLegacyRowsAndLinks();
    }

    // Выделенная пустая база данных CI. Применяем предыдущую схему до запуска миграций и проверки схемы Spring Boot.

    /**
     * Подготавливает схему прежней версии для проверки обновления существующей установки.
     */
    @DynamicPropertySource
    static void legacy(DynamicPropertyRegistry properties) throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:postgresql://localhost:5432/timecontour_ci",
            "timecontour", "password");
             ClassLoaderResourceAccessor resources = new ClassLoaderResourceAccessor()) {
            PostgresDatabase database = new PostgresDatabase();
            database.setConnection(new JdbcConnection(connection));
            try (liquibase.Liquibase migrations = new liquibase.Liquibase("db/changelog/db.changelog-master.yaml", resources, database)) {
                liquibase.Contexts ctx = new liquibase.Contexts();
                liquibase.LabelExpression labels = new liquibase.LabelExpression();
                List<ChangeSet> pending = migrations.listUnrunChangeSets(ctx, labels);
                long count = pending.stream().takeWhile(change -> !change.getId().equals("009-project-tasks")).count();
                Assertions.assertTrue(count > 0 && count < pending.size(), "Use an empty CI database");
                migrations.update((int) count, ctx, labels);
                try (Statement statement = connection.createStatement()) {
                    statement.execute("""
                        insert into users(id,email,first_name,last_name)
                        values(md5('user')::uuid,'demo@example.org','Анна','Тест');
                        insert into user_notifications(id, user_id, message, kind, is_read)
                        values(md5('notification')::uuid, md5('user')::uuid, 'Уведомление до миграции', 'INFO', true);
                        insert into projects(id,code,name,plan_start_date,plan_end_date)
                        values(md5('p')::uuid,'P','Проект',current_date,current_date+10);
                        insert into departments(id,project_id,code,name)
                        values(md5('dept')::uuid,md5('p')::uuid,'SUPPLY','Снабжение');
                        insert into project_members(id,user_id,project_id,role)
                        values(md5('m')::uuid,md5('user')::uuid,md5('p')::uuid,'FOREMAN');
                        insert into work_items(id,project_id,code,title,unit,planned_volume,completed_volume,
                          plan_start_date,plan_end_date,status,responsible_user_id)
                        values(md5('w')::uuid,md5('p')::uuid,'W','Работа','м',100,15,current_date,
                          current_date+2,'IN_PROGRESS',md5('user')::uuid);
                        insert into work_reports(id,work_item_id,author_user_id,report_date,completed_volume,
                          worker_count,downtime_hours,comment)
                        values(md5('r')::uuid,md5('w')::uuid,md5('user')::uuid,current_date,15,2,0,'Смена');
                        insert into department_tasks(id,project_id,department_id,title,due_date,status)
                        values(md5('w')::uuid,md5('p')::uuid,md5('dept')::uuid,'Заказ',current_date,'OPEN');
                        insert into department_task_works(task_id,work_id) values(md5('w')::uuid,md5('w')::uuid);
                        """);
                    connection.commit();
                    int beforeRefactor = (int) pending.stream()
                        .takeWhile(change -> !change.getId().equals("015-reports-and-queue")).count();
                    migrations.update(beforeRefactor - (int) count, ctx, labels);
                    // Как в SQL-версии 009, имя ограничения выбирает сам PostgreSQL.
                    statement.execute("""
                        ALTER TABLE ai_risk DROP CONSTRAINT ai_risk_analysis_run_id_uq;
                        ALTER TABLE ai_risk ADD UNIQUE (project_id, fingerprint, analysis_run_id);
                        """);
                    statement.execute("""
                        INSERT INTO ai_risk(id, project_id, task_id, category, severity, title, description,
                            potential_consequences, related_tasks, status, fingerprint, analysis_run_id,
                            is_current, last_detected_at, created_at, updated_at)
                        SELECT md5(kind)::uuid, md5('p')::uuid, md5('w')::uuid, kind, 'HIGH', kind, kind, kind,
                            jsonb_build_object('causeTaskIds', jsonb_build_array(md5('w')::uuid),
                                               'affectedTaskIds', jsonb_build_array(md5('w')::uuid)),
                            state, md5(kind), md5('same-run')::uuid, true, now(), now() - age_days * interval '1 day', now()
                        FROM (VALUES ('SUPPLY','OPEN',2), ('SCHEDULE','ACKNOWLEDGED',1)) v(kind,state,age_days)
                        """);
                    connection.commit();
                }
            }
        }
    }

    /**
     * Проверяет сохранение исторических строк и связей задач при упрощении схемы.
     */
    @Test
    void migrationPreservesLegacyRowsAndLinks() {
        List<String> assertions = List.of(
            "select count(*) from tasks t join time_contour_archive.task_details_before_simplification a on a.id=t.id where t.code='W' and a.progress=15 and a.completed_volume=15 and t.assignee_member_id=md5('m')::uuid",
            "select count(*) from task_comments where text='Смена'",
            "select count(*) from time_contour_archive.comment_metrics where completed_volume_delta=15",
            "select count(*) from shift_reports r join shift_report_tasks l on l.shift_report_id=r.id "
                + "where r.author_member_id=md5('m')::uuid and l.task_id=md5('w')::uuid and r.description like '%15%'",
            "select count(*) from task_relations where task_id<related_task_id",
            "select count(*) from time_contour_archive.work_reports",
            "select count(*) from tasks where title='Заказ' and id<>md5('w')::uuid");
        for (String sql : assertions) {
            Assertions.assertEquals(1, count(sql));
        }
    }

    /** Проверяет совпадение отпечатков после удаления категорий и сохранность обеих версий. */
    @Test
    void projectRiskMigrationPreservesStatusesAndCurrentIndex() {
        Assertions.assertEquals(2, count("""
            SELECT count(*) FROM time_contour_archive.risk_metadata WHERE analysis_run_id = md5('same-run')::uuid
            """));
        Assertions.assertEquals(2, count("""
            SELECT count(*) FROM ai_risk WHERE fingerprint = encode(sha256(convert_to(
                md5('w')::uuid::text || ':' || md5('w')::uuid::text, 'UTF8')), 'hex')
            """));
        Assertions.assertEquals(1, count("SELECT count(*) FROM ai_risk WHERE is_current AND status='ACKNOWLEDGED'"));
        Assertions.assertEquals(1, count("SELECT count(*) FROM ai_risk WHERE NOT is_current AND status='OPEN'"));
        Assertions.assertEquals(1, count("""
            SELECT count(*) FROM pg_indexes WHERE schemaname = current_schema() AND indexname = 'current_risk'
                AND indexdef LIKE 'CREATE UNIQUE INDEX%project_id, fingerprint%WHERE is_current%'
            """));
    }

    /**
     * Проверяет сохранение данных уведомлений и ограничений после переименования таблицы.
     */
    @Test
    void migrationRenamesNotificationsPreservingDataAndConstraints() {
        Assertions.assertEquals(1, count("""
            select count(*) from notifications
            where id = md5('notification')::uuid and user_id = md5('user')::uuid
                and message = 'Уведомление до миграции' and kind = 'INFO' and is_read
            """));
        Assertions.assertEquals(1, count("select count(*) where to_regclass('user_notifications') is null"));
        Assertions.assertEquals(1, count("select count(*) where to_regclass('notifications_user_created_idx') is not null"));
        Assertions.assertEquals(2, count("""
            select count(*) from pg_constraint where conrelid = 'notifications'::regclass
                and (conname = 'notifications_pkey' and contype = 'p'
                    or conname = 'notifications_user_id_fk' and contype = 'f'
                    and confrelid = 'users'::regclass and confdeltype = 'c')
            """));
    }

    /**
     * Проверяет переименование уведомлений при наличии прежней SQL-миграции.
     */
    @Test
    void renameNotificationsSupportsPreviousSqlMigration() throws Exception {
        // В отдельной схеме воспроизводим имя внешнего ключа, созданное старой SQL-миграцией 009.
        String schema = "notification_legacy_test";
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("create schema " + schema);
        }
        try {
            try (Connection connection = DriverManager.getConnection("jdbc:postgresql://localhost:5432/timecontour_ci",
                "timecontour", "password");
                 ClassLoaderResourceAccessor resources = new ClassLoaderResourceAccessor()) {
                connection.setSchema(schema);
                try (Statement statement = connection.createStatement()) {
                    statement.execute("""
                        create table users (id uuid primary key);
                        create table user_notifications (
                            id uuid primary key,
                            user_id uuid not null references users(id) on delete cascade,
                            created_at timestamptz not null default current_timestamp
                        );
                        create index user_notifications_user_created_idx on user_notifications(user_id, created_at desc);
                        insert into users(id) values(md5('legacy-user')::uuid);
                        insert into user_notifications(id, user_id)
                        values(md5('legacy-notification')::uuid, md5('legacy-user')::uuid);
                        """);
                }
                PostgresDatabase database = new PostgresDatabase();
                database.setConnection(new JdbcConnection(connection));
                database.setDefaultSchemaName(schema);
                database.setLiquibaseSchemaName(schema);
                try (liquibase.Liquibase migrations = new liquibase.Liquibase(
                    "db/changelog/migrations/010-rename-notifications.yaml", resources, database)) {
                    migrations.update(new liquibase.Contexts(), new liquibase.LabelExpression());
                    try (Statement statement = connection.createStatement(); ResultSet resultSet = statement.executeQuery("""
                        select count(*) from pg_constraint
                        where conrelid = 'notifications'::regclass
                            and conname = 'notifications_user_id_fk' and contype = 'f'
                            and confrelid = 'users'::regclass and confdeltype = 'c'
                        """)) {
                        Assertions.assertTrue(resultSet.next());
                        Assertions.assertEquals(1, resultSet.getInt(1));
                    }
                    try (Statement statement = connection.createStatement(); ResultSet resultSet = statement.executeQuery("""
                        select count(*) from notifications where id = md5('legacy-notification')::uuid
                            and user_id = md5('legacy-user')::uuid
                        """)) {
                        Assertions.assertTrue(resultSet.next());
                        Assertions.assertEquals(1, resultSet.getInt(1));
                    }
                }
            }
        } finally {
            try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
                statement.execute("drop schema " + schema + " cascade");
            }
        }
    }

    /**
     * Проверяет наличие обязательных таблиц и ограничений схемы проекта после миграций.
     */
    @Test
    void liquibaseCreatesConstructionWorkspaceSchema() {
        for (String table : List.of("users", "user_credentials", "user_roles", "projects",
            "departments", "project_members", "tasks", "task_relations", "task_comments", "ai_risk", "ai_usage", "notifications")) {
            assertNotNull(count("select count(*) from " + table));
        }
    }
}
