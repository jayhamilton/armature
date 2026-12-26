package com.addf.backend.armature.channel.internal;

import com.addf.backend.armature.PostgresTest;
import com.addf.backend.armature.channel.DigestRepository;
import com.addf.backend.armature.channel.DigestRepositoryContract;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The PostgreSQL adapter passes the same digest repository contract as the in memory one. */
class JdbcDigestRepositoryTest extends PostgresTest {

    @Autowired
    JdbcDigestRepository repository;

    @Autowired
    JdbcClient jdbc;

    @Nested
    class Contract extends DigestRepositoryContract {

        @Override
        protected DigestRepository newRepository() {
            jdbc.sql("TRUNCATE digest").update();
            return repository;
        }
    }
}
