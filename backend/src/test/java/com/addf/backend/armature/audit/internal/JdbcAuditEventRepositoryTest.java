package com.addf.backend.armature.audit.internal;

import com.addf.backend.armature.PostgresTest;
import com.addf.backend.armature.audit.AuditEventRepository;
import com.addf.backend.armature.audit.AuditEventRepositoryContract;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The PostgreSQL adapter passes the same audit repository contract as the in memory one. */
class JdbcAuditEventRepositoryTest extends PostgresTest {

    @Autowired
    JdbcAuditEventRepository repository;

    @Autowired
    JdbcClient jdbc;

    @Nested
    class Contract extends AuditEventRepositoryContract {

        @Override
        protected AuditEventRepository newRepository() {
            jdbc.sql("DELETE FROM audit_event").update();
            return repository;
        }
    }
}
