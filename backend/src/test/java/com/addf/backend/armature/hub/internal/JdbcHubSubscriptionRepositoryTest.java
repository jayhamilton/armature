package com.addf.backend.armature.hub.internal;

import com.addf.backend.armature.PostgresTest;
import com.addf.backend.armature.hub.HubSubscriptionRepository;
import com.addf.backend.armature.hub.HubSubscriptionRepositoryContract;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The PostgreSQL adapter passes the same hub subscription repository contract as the in memory one. */
class JdbcHubSubscriptionRepositoryTest extends PostgresTest {

    @Autowired
    JdbcHubSubscriptionRepository repository;

    @Autowired
    JdbcClient jdbc;

    @Nested
    class Contract extends HubSubscriptionRepositoryContract {

        @Override
        protected HubSubscriptionRepository newRepository() {
            jdbc.sql("TRUNCATE hub_subscription").update();
            return repository;
        }
    }
}
