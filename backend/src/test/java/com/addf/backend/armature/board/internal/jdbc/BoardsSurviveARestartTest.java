package com.addf.backend.armature.board.internal.jdbc;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.addf.backend.armature.ArmatureApplication;
import com.addf.backend.armature.board.Board;
import com.addf.backend.armature.board.BoardDetails;
import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.identity.internal.IdentityStore;
import com.addf.backend.armature.identity.internal.UserAccount;
import com.addf.backend.armature.board.RowLayout;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * The INC-01b demo as a test: a board saved by one run of the application is there, unchanged,
 * when the application starts again against the same database.
 */
@Tag("postgres")
@Testcontainers(disabledWithoutDocker = true)
class BoardsSurviveARestartTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @Test
    void aSavedBoardIsStillThereAfterARestart() {
        Board saved;
        Actor alice;
        try (ConfigurableApplicationContext first = start()) {
            alice = alice(first);
            saved = first.getBean(BoardService.class).create(alice, new BoardDetails("Survivor", null, null, null),
                    List.of(RowLayout.TWO_COL_EQUAL));
        }
        try (ConfigurableApplicationContext second = start()) {
            // The demo users are created once, so Alice is the same person after the restart.
            assertThat(alice(second)).isEqualTo(alice);
            assertThat(second.getBean(BoardService.class).board(alice, saved.id())).isEqualTo(saved);
        }
    }

    private static Actor alice(ConfigurableApplicationContext context) {
        UserAccount user = context.getBean(IdentityStore.class).userByEmail(SignedInClients.ALICE).orElseThrow();
        return new Actor(user.id(), user.organizationId(), user.displayName());
    }

    private static ConfigurableApplicationContext start() {
        // Command line arguments, so they outrank application-postgres.properties.
        return new SpringApplicationBuilder(ArmatureApplication.class)
                .profiles("postgres")
                .run("--server.port=0",
                        "--spring.ai.ollama.init.pull-model-strategy=never",
                        "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                        "--spring.datasource.username=" + POSTGRES.getUsername(),
                        "--spring.datasource.password=" + POSTGRES.getPassword());
    }
}
