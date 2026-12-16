package com.veritextguard;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Live PostgreSQL integration verification.
 * Runs only when RUN_POSTGRES_IT=true and veritext_guard_dev is configured via environment variables.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "RUN_POSTGRES_IT", matches = "true")
class PostgresLiveIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void databaseHas13TablesAndSeededRoles() {
        Integer tableCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'public'",
                Integer.class
        );
        assertThat(tableCount).isEqualTo(13);

        Integer roleCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM roles", Integer.class);
        assertThat(roleCount).isEqualTo(3);
    }
}
