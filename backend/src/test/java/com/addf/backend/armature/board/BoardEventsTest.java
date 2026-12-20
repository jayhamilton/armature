package com.addf.backend.armature.board;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.identity.SignedInClients;

import tools.jackson.databind.JsonNode;

/**
 * Every transition publishes exactly one domain event, and a refused one publishes none (SPEC-INC-02,
 * 02b). Alice owns the board and walks it through every state.
 */
@RecordApplicationEvents
class BoardEventsTest extends ApiTest {

    @Autowired
    ApplicationEvents events;

    private String id;
    private String href;

    @BeforeEach
    void aliceMakesADraft() {
        JsonNode board = client.post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"Events\",\"rows\":[]}")
                .exchange().expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
        id = board.get("id").asString();
        href = board.get("href").asString();
        events.clear();
    }

    @Test
    void eachTransitionPublishesOneEventNamingTheBoardTheStatesAndTheVersion() {
        fire("publish", 1);
        fire("lock", 2);
        fire("unlock", 3);
        fire("archive", 4);

        List<BoardLifecycleEvent> published = lifecycleEvents();
        assertThat(published).extracting(BoardLifecycleEvent::type).containsExactly(BoardPublished.TYPE,
                BoardLocked.TYPE, BoardUnlocked.TYPE, BoardArchived.TYPE);
        assertThat(published).extracting(event -> event.from() + ">" + event.to()).containsExactly(
                "DRAFT>PUBLISHED", "PUBLISHED>LOCKED", "LOCKED>PUBLISHED", "PUBLISHED>ARCHIVED");
        assertThat(published).extracting(BoardLifecycleEvent::boardVersion).containsExactly(2L, 3L, 4L, 5L);
        assertThat(published).allSatisfy(event -> {
            assertThat(event.subject()).isEqualTo(id);
            assertThat(event.organization()).isNotBlank();
            assertThat(event.actor()).isNotBlank();
            assertThat(event.schemaVersion()).isEqualTo(1);
        });
        assertThat(published).extracting(BoardLifecycleEvent::id).doesNotHaveDuplicates();
    }

    @Test
    void discardingADraftIsItsOwnEvent() {
        fire("discard", 1);

        assertThat(lifecycleEvents()).singleElement().isInstanceOf(BoardDiscarded.class)
                .extracting(BoardLifecycleEvent::to).isEqualTo("ARCHIVED");
    }

    @Test
    void aRefusedOrStaleTransitionPublishesNothing() {
        client.post().uri(href + "/lock").header("If-Match", "\"1\"").exchange().expectStatus().isEqualTo(409);
        client.post().uri(href + "/publish").header("If-Match", "\"7\"").exchange().expectStatus().isEqualTo(412);
        signedIn.as(SignedInClients.BOB).post().uri(href + "/publish").header("If-Match", "\"1\"").exchange().expectStatus()
                .isNotFound();

        assertThat(lifecycleEvents()).isEmpty();
    }

    private List<BoardLifecycleEvent> lifecycleEvents() {
        return events.stream(BoardLifecycleEvent.class).toList();
    }

    private void fire(String transition, long version) {
        client.post().uri(href + "/" + transition).header("If-Match", "\"" + version + "\"").exchange()
                .expectStatus().isOk();
    }
}
