package com.addf.backend.armature.channel.internal;

import com.addf.backend.armature.PostgresTest;
import com.addf.backend.armature.channel.NotificationPreferenceRepository;
import com.addf.backend.armature.channel.NotificationPreferenceRepositoryContract;
import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The PostgreSQL adapter passes the same notification preference repository contract as the in memory one. */
class JdbcNotificationPreferenceRepositoryTest extends PostgresTest {

    @Autowired
    JdbcNotificationPreferenceRepository repository;

    @Autowired
    JdbcClient jdbc;

    @Nested
    class Contract extends NotificationPreferenceRepositoryContract {

        @Override
        protected NotificationPreferenceRepository newRepository() {
            jdbc.sql("TRUNCATE notification_preference").update();
            return repository;
        }
    }
}
