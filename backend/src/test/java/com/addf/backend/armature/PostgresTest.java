package com.addf.backend.armature;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base for tests that run the whole application on the {@code postgres} profile against a real
 * PostgreSQL in a container. Every subclass shares one container and one application context.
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

    /** The same major as {@code backend/compose.yaml}. Started once, removed by Testcontainers at exit. */
    @ServiceConnection
    protected static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @BeforeAll
    static void startPostgres() {
        POSTGRES.start();
    }
}
