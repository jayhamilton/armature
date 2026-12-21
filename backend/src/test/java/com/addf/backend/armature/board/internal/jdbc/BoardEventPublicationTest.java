package com.addf.backend.armature.board.internal.jdbc;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.context.WebApplicationContext;

import com.addf.backend.armature.PostgresTest;
import com.addf.backend.armature.board.BoardLifecycleEvent;
import com.addf.backend.armature.board.BoardLocked;
import com.addf.backend.armature.identity.SignedInClients;

import tools.jackson.databind.JsonNode;

/**
 * On PostgreSQL, Modulith's event publication registry records each board event for each
 * transactional listener in the same transaction as the change, and completes it once the listener
 * has run (SPEC-INC-02, 02b and decision 10). The event stream listens this way too (INC-04c); this test
 * brings a listener of its own and checks the publications recorded for it.
 */
@Import(BoardEventPublicationTest.Listening.class)
class BoardEventPublicationTest extends PostgresTest {

    @Autowired
    WebApplicationContext context;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    Listening listening;

    @Test
    void aTransitionLeavesOneCompletedPublicationForTheListener() {
        RestTestClient client = new SignedInClients(context).as(SignedInClients.ALICE);
        JsonNode board = client.post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"Recorded\",\"rows\":[]}")
                .exchange().expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
        String href = board.get("href").asString();
        client.post().uri(href + "/publish").header("If-Match", "\"1\"").exchange().expectStatus().isOk();
        client.post().uri(href + "/lock").header("If-Match", "\"2\"").exchange().expectStatus().isOk();

        String id = board.get("id").asString();
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT event_type, serialized_event, completion_date FROM event_publication
                WHERE serialized_event LIKE ? AND listener_id LIKE ? ORDER BY publication_date""", "%" + id + "%",
                "%" + Listening.class.getSimpleName() + "%");
        assertThat(rows).hasSize(2).allSatisfy(row -> assertThat(row.get("completion_date")).isNotNull());
        assertThat(rows.get(1).get("event_type")).isEqualTo(BoardLocked.class.getName());
        assertThat((String) rows.get(1).get("serialized_event")).contains("\"from\":\"PUBLISHED\"", "\"to\":\"LOCKED\"");
        assertThat(listening.heard()).filteredOn(event -> event.subject().equals(id)).hasSize(2);
    }

    /** A listener that runs after commit, so the registry records a publication for it. */
    @TestConfiguration(proxyBeanMethods = false)
    static class Listening {

        private final List<BoardLifecycleEvent> heard = new CopyOnWriteArrayList<>();

        List<BoardLifecycleEvent> heard() {
            return heard;
        }

        @TransactionalEventListener
        void on(BoardLifecycleEvent event) {
            heard.add(event);
        }
    }
}
