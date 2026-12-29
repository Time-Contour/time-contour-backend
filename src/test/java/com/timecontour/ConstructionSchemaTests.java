package com.timecontour;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import jakarta.persistence.EntityManager;
import liquibase.integration.spring.SpringLiquibase;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named="TC_MIGRATION_TEST",matches="true")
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

    private long count(String sql) {
        return ((Number) em.createNativeQuery(sql).getSingleResult()).longValue();
    }

    @Test
    void existingInstallationRecognizesOldAuthorsAndSqlPaths() throws Exception {
        // Only this disposable CI database is rewritten to simulate the previous release.
        try (var connection = dataSource.getConnection(); var stmt = connection.createStatement()) {
            org.junit.jupiter.api.Assertions.assertEquals(9, stmt.executeUpdate("""
                    update databasechangelog set
                        author = case when id < '005' then 'includeAll' else 'timecontour' end,
                        filename = case when id < '005' or id = '009-project-tasks'
                                        then replace(filename, '.yaml', '.sql') else filename end,
                        id = case when id < '005' then 'raw' else id end
                    where author = 'imareev' and id between '001' and '009-project-tasks'
                    """));
        }
        var update = new SpringLiquibase();
        update.setDataSource(dataSource);
        update.setChangeLog("classpath:db/changelog/db.changelog-master.yaml");
        update.afterPropertiesSet();
        org.junit.jupiter.api.Assertions.assertEquals(9, count(
                "select count(*) from databasechangelog where author='imareev' and exectype='MARK_RAN'"));
        migrationPreservesLegacyRowsAndLinks();
    }

    // A dedicated, empty CI database. Apply the previous schema before Boot migrates and validates it.
    @org.springframework.test.context.DynamicPropertySource
    static void legacy(org.springframework.test.context.DynamicPropertyRegistry properties) throws Exception {
        try (var connection=java.sql.DriverManager.getConnection("jdbc:postgresql://localhost:5432/timecontour_ci",
                "timecontour","password");
             var resources=new liquibase.resource.ClassLoaderResourceAccessor()) {
            var database=new liquibase.database.core.PostgresDatabase();
            database.setConnection(new liquibase.database.jvm.JdbcConnection(connection));
            try (var migrations=new liquibase.Liquibase("db/changelog/db.changelog-master.yaml",resources,database)) {
                var ctx=new liquibase.Contexts();
                var labels=new liquibase.LabelExpression();
                var pending=migrations.listUnrunChangeSets(ctx,labels);
                var count=pending.stream().takeWhile(change->!change.getId().equals("009-project-tasks")).count();
                org.junit.jupiter.api.Assertions.assertTrue(count>0 && count<pending.size(),"Use an empty CI database");
                migrations.update((int)count,ctx,labels);
                try (var statement=connection.createStatement()) {
                    statement.execute("""
                            insert into users(id,email,first_name,last_name)
                            values(md5('user')::uuid,'demo@example.org','Анна','Тест');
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
                }
            }
        }
    }

    @Test
    void migrationPreservesLegacyRowsAndLinks() {
        var assertions=java.util.List.of(
                "select count(*) from tasks where code='W' and progress=15 and completed_volume=15 and assignee_member_id=md5('m')::uuid",
                "select count(*) from task_comments where text='Смена' and completed_volume_delta=15",
                "select count(*) from task_relations where task_id<related_task_id",
                "select count(*) from time_contour_archive.work_reports",
                "select count(*) from tasks where title='Заказ' and id<>md5('w')::uuid");
        for (var sql:assertions) org.junit.jupiter.api.Assertions.assertEquals(1,count(sql));
    }

    @Test
    void liquibaseCreatesConstructionWorkspaceSchema() {
        for (String table : java.util.List.of("users","user_credentials","user_roles","projects",
                "departments","project_members","tasks","task_relations","task_comments","ai_risk","ai_usage","user_notifications")) {
            assertNotNull(count("select count(*) from "+table));
        }
    }
}
