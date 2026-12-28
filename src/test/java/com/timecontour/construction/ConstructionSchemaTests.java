package com.timecontour.construction;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:construction-schema;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE ALIAS IF NOT EXISTS GEN_RANDOM_UUID FOR 'java.util.UUID.randomUUID'",
        "spring.datasource.hikari.maximum-pool-size=1",
        "spring.datasource.hikari.minimum-idle=1"
})
@ActiveProfiles("test")
class ConstructionSchemaTests {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void liquibaseCreatesConstructionWorkspaceSchema() {
        assertNotNull(jdbcTemplate.queryForObject("select count(*) from projects", Integer.class));
        assertNotNull(jdbcTemplate.queryForObject("select count(*) from project_members", Integer.class));
        assertNotNull(jdbcTemplate.queryForObject("select count(*) from work_items", Integer.class));
        assertNotNull(jdbcTemplate.queryForObject("select count(*) from work_reports", Integer.class));
        assertNotNull(jdbcTemplate.queryForObject("select count(*) from work_dependencies", Integer.class));
        assertNotNull(jdbcTemplate.queryForObject("select count(*) from department_tasks", Integer.class));
        assertNotNull(jdbcTemplate.queryForObject("select count(*) from risk_decisions", Integer.class));
        assertNotNull(jdbcTemplate.queryForObject("select count(*) from audit_logs", Integer.class));
    }
}
