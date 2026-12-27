package com.addf.backend.armature;

import java.util.Base64;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base for tests that run the whole application on the {@code postgres} profile against a real
 * PostgreSQL in a container. Every subclass shares one container and one application context.
 *
 * <p>The application connects as {@code armature_app}, a role that is neither a superuser nor the tables' owner, as
 * a production deployment should (SPEC-INC-10, 10b); Flyway migrates as the container's owner role. So every test
 * here runs under the row level security policies.
 *
 * <p>Where no Docker is available these tests are skipped, not failed. They are also tagged
 * {@code postgres}, so a machine whose Docker runs only Windows containers (the Windows CI runners)
 * leaves them out with {@code -DexcludedGroups=live-model,tool-eval,postgres}.
 */
@Tag("postgres")
@SpringBootTest(properties = "spring.ai.ollama.init.pull-model-strategy=never")
@ActiveProfiles("postgres")
@Testcontainers(disabledWithoutDocker = true)
public abstract class PostgresTest {

    /** The role the application connects as. */
    public static final String APPLICATION_ROLE = "armature_app";

    /** The same major as {@code backend/compose.yaml}. Started once, removed by Testcontainers at exit. */
    protected static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine")
            .withInitScript("db/armature-app-role.sql");

    @BeforeAll
    static void startPostgres() {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void connections(DynamicPropertyRegistry properties) {
        POSTGRES.start();
        properties.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        properties.add("spring.datasource.username", () -> APPLICATION_ROLE);
        properties.add("spring.datasource.password", () -> APPLICATION_ROLE);
        properties.add("spring.flyway.user", POSTGRES::getUsername);
        properties.add("spring.flyway.password", POSTGRES::getPassword);
        properties.add("armature.datasource.credential-key", () -> Base64.getEncoder().encodeToString(new byte[32]));
    }
}
