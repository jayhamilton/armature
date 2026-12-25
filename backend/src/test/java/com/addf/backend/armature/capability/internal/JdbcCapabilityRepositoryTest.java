package com.addf.backend.armature.capability.internal;

import com.addf.backend.armature.PostgresTest;
import com.addf.backend.armature.capability.CapabilityRepository;
import com.addf.backend.armature.capability.CapabilityRepositoryContract;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The PostgreSQL adapter passes the same capability repository contract as the in memory one. */
class JdbcCapabilityRepositoryTest extends PostgresTest {

    @Autowired
    JdbcCapabilityRepository repository;

    @Autowired
    JdbcClient jdbc;

    @Nested
    class Contract extends CapabilityRepositoryContract {

        @Override
        protected CapabilityRepository newRepository() {
            jdbc.sql("TRUNCATE capability").update();
            return repository;
        }
    }
}
