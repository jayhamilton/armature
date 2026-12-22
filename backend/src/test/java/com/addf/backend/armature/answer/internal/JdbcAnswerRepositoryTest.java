package com.addf.backend.armature.answer.internal;

import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.addf.backend.armature.PostgresTest;
import com.addf.backend.armature.answer.AnswerRepository;
import com.addf.backend.armature.answer.AnswerRepositoryContract;

/** The PostgreSQL adapter passes the same answer repository contract as the in memory one. */
class JdbcAnswerRepositoryTest extends PostgresTest {

    @Autowired
    JdbcAnswerRepository repository;

    @Autowired
    JdbcClient jdbc;

    @Nested
    class Contract extends AnswerRepositoryContract {

        @Override
        protected AnswerRepository newRepository() {
            jdbc.sql("TRUNCATE answer").update();
            return repository;
        }
    }
}
