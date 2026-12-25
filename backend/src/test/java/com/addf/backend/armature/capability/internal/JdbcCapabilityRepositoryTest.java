package com.addf.backend.armature.capability.internal;

import com.addf.backend.armature.PostgresTest;
import com.addf.backend.armature.capability.CapabilityRepository;
import com.addf.backend.armature.capability.CapabilityRepositoryContract;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;

/** The PostgreSQL adapter passes the same capability repository contract as the in memory one. */
class JdbcCapabilityRepositoryTest extends PostgresTest {

    @Autowired
    JdbcCapabilityRepository repository;

    @Nested
    class Contract extends CapabilityRepositoryContract {

        @Override
        protected CapabilityRepository newRepository() {
            // No truncate: the demo's capabilities stay, because other tests read through them.
            return repository;
        }
    }
}
