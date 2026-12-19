package com.addf.backend.armature.identity.internal;

import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.addf.backend.armature.PostgresTest;

/** The PostgreSQL adapter passes the same identity store contract as the in memory one. */
class JdbcIdentityStoreTest extends PostgresTest {

    @Autowired
    JdbcIdentityStore store;

    @Autowired
    JdbcClient jdbc;

    @Nested
    class Contract extends IdentityStoreContract {

        @Override
        protected IdentityStore newStore() {
            // Only what the contract adds; the demo users stay, because other tests sign in as them.
            jdbc.sql("DELETE FROM user_account WHERE email IN ('dana@example.com', 'frank@example.com')").update();
            jdbc.sql("DELETE FROM organization WHERE id = 'initech'").update();
            return store;
        }
    }
}
