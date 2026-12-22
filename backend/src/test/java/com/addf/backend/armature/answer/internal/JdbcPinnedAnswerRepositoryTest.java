package com.addf.backend.armature.answer.internal;

import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.addf.backend.armature.PostgresTest;
import com.addf.backend.armature.answer.PinnedAnswerRepository;
import com.addf.backend.armature.answer.PinnedAnswerRepositoryContract;

/** The PostgreSQL adapter passes the same pinned answer repository contract as the in memory one. */
class JdbcPinnedAnswerRepositoryTest extends PostgresTest {

    @Autowired
    JdbcPinnedAnswerRepository repository;

    @Autowired
    JdbcClient jdbc;

    @Nested
    class Contract extends PinnedAnswerRepositoryContract {

        @Override
        protected PinnedAnswerRepository newRepository() {
            jdbc.sql("TRUNCATE pinned_answer").update();
            return repository;
        }
    }
}
