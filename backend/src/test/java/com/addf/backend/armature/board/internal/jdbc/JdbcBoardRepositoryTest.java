package com.addf.backend.armature.board.internal.jdbc;

import com.addf.backend.armature.PostgresTest;
import com.addf.backend.armature.board.BoardRepository;
import com.addf.backend.armature.board.BoardRepositoryContract;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The PostgreSQL adapter passes the same repository contract as the in memory one. */
class JdbcBoardRepositoryTest extends PostgresTest {

    @Autowired
    JdbcBoardRepository repository;

    @Autowired
    JdbcClient jdbc;

    @Nested
    class Contract extends BoardRepositoryContract {

        @Override
        protected BoardRepository newRepository() {
            jdbc.sql("TRUNCATE board CASCADE").update();
            return repository;
        }

        @Override
        protected void tenantExists(String organizationId, String userId) {
            jdbc.sql("INSERT INTO organization (id, name) VALUES (?, ?) ON CONFLICT DO NOTHING")
                    .params(organizationId, organizationId).update();
            jdbc.sql("""
                    INSERT INTO user_account (id, organization_id, email, display_name, password_hash)
                    VALUES (?, ?, ?, ?, '{noop}unused') ON CONFLICT DO NOTHING
                    """).params(userId, organizationId, userId + "@contract.example", userId).update();
        }
    }
}
