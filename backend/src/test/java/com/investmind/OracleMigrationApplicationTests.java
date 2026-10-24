package com.investmind;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("oracle-test")
@EnabledIfEnvironmentVariable(
        named = "RUN_ORACLE_TESTS",
        matches = "true"
)
class OracleMigrationApplicationTests {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void flywayMigrationsAndJpaMappingsAreValid() {
        Long migrationsAplicadas = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM \"flyway_schema_history\" "
                        + "WHERE \"success\" = 1",
                Long.class
        );

        Long perguntasAtivas = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM perguntas WHERE ativa = TRUE",
                Long.class
        );

        Long alternativas = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM alternativas",
                Long.class
        );

        assertEquals(2L, migrationsAplicadas);
        assertEquals(10L, perguntasAtivas);
        assertEquals(30L, alternativas);
    }
}
