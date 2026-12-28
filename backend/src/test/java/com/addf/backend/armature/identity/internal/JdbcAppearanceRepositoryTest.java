package com.addf.backend.armature.identity.internal;

import com.addf.backend.armature.PostgresTest;
import com.addf.backend.armature.identity.AppearanceRepository;
import com.addf.backend.armature.identity.AppearanceRepositoryContract;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The PostgreSQL adapter passes the same appearance repository contract as the in memory one. */
class JdbcAppearanceRepositoryTest extends PostgresTest {

    @Autowired
    JdbcAppearanceRepository repository;

    @Autowired
    JdbcClient jdbc;

    @Nested
    class Contract extends AppearanceRepositoryContract {

        @Override
        protected AppearanceRepository newRepository() {
            jdbc.sql("TRUNCATE appearance").update();
            return repository;
        }
    }
}
