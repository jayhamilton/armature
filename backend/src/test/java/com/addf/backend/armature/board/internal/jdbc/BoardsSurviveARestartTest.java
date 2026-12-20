package com.addf.backend.armature.board.internal.jdbc;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import com.addf.backend.armature.ArmatureApplication;
import com.addf.backend.armature.board.Board;
import com.addf.backend.armature.board.BoardDetails;
import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.identity.internal.IdentityStore;
import com.addf.backend.armature.identity.internal.UserAccount;
import com.addf.backend.armature.board.RowLayout;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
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
            // Reading a board is checked by method security, which asks who is signed in.
            SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(alice.userId(), null));
            try {
                assertThat(second.getBean(BoardService.class).board(alice, saved.id())).isEqualTo(saved);
            } finally {
                SecurityContextHolder.clearContext();
            }
        }
    }

    private static Actor alice(ConfigurableApplicationContext context) {
        UserAccount user = context.getBean(IdentityStore.class).userByEmail(SignedInClients.ALICE).orElseThrow();
        return context.getBean(ActorResolver.class).resolve(user.id(), Map.of("sub", user.id())).orElseThrow();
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
