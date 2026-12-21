package com.addf.backend.armature.board.internal.jdbc;

import org.junit.jupiter.api.Nested;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.addf.backend.armature.PostgresTest;
import com.addf.backend.armature.board.BoardCompositionRepository;
import com.addf.backend.armature.board.BoardCompositionRepositoryContract;

/** The PostgreSQL adapter passes the same composition repository contract as the in memory one. */
class JdbcBoardCompositionRepositoryTest extends PostgresTest {

    @Autowired
    JdbcBoardCompositionRepository repository;

    @Autowired
    JdbcClient jdbc;

    @Nested
    class Contract extends BoardCompositionRepositoryContract {

        @Override
        protected BoardCompositionRepository newRepository() {
            jdbc.sql("TRUNCATE board_composition").update();
            return repository;
        }
    }
}
