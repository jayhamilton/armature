package com.addf.backend.armature.board;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.problem.ProblemType;
import com.addf.backend.armature.problem.ProducesProblem;

import tools.jackson.databind.JsonNode;

/**
 * Board transitions and the links that offer them (SPEC-INC-02, 02a): a link is present only when the
 * lifecycle allows the action and the actor may take it, and the API enforces the same rule. Alice is
 * the Default organization's admin and owns the board; Bob has no role until she shares it.
 */
class BoardLifecycleApiTest extends ApiTest {

    private static final MediaType MERGE_PATCH = MediaType.valueOf("application/merge-patch+json");

    private JsonNode board;
    private String href;

    @BeforeEach
    void aliceMakesADraft() {
        board = client.post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"Quarterly review\",\"description\":\"lifecycle\",\"rows\":[{\"structure\":\"one_col\"}]}")
                .exchange().expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
        href = board.get("href").asString();
    }

    @Test
    void aDraftOffersItsOwnerPublishAndDiscardButNotLock() {
        assertThat(relations(board)).containsExactly("self", "curies", "arm:configure", "arm:remove", "arm:share",
                "arm:publish", "arm:discard");
        assertThat(board.at("/_links/curies/0/href").asString())
                .isEqualTo("https://jayhamilton.github.io/armature/relations/{rel}");
        assertThat(board.at("/_links/arm:publish/href").asString()).isEqualTo(href + "/publish");
    }

    @Test
    @ProducesProblem("board-read-only")
    void aLockedBoardRefusesChangesAndOffersOnlyUnlock() {
        JsonNode published = fire("publish", 1);
        assertThat(published.get("state").asString()).isEqualTo("PUBLISHED");
        assertThat(relations(published)).contains("arm:lock", "arm:archive").doesNotContain("arm:publish");

        JsonNode locked = fire("lock", 2);
        assertThat(locked.get("state").asString()).isEqualTo("LOCKED");
        assertThat(relations(locked)).containsExactly("self", "curies", "arm:remove", "arm:share", "arm:unlock");

        expectProblem(client.patch().uri(href).contentType(MERGE_PATCH).header("If-Match", "\"3\"")
                .body("{\"title\":\"Changed anyway\"}").exchange(), ProblemType.BOARD_READ_ONLY)
                .jsonPath("$.detail").isEqualTo("The board is LOCKED, so its details, rows, and gadgets cannot change.");
        assertThat(read(client, href).get("title").asString()).isEqualTo("Quarterly review");
        expectProblem(client.post().uri(href + "/row").contentType(MediaType.APPLICATION_JSON).header("If-Match", "\"3\"")
                .body("{\"structure\":\"one_col\"}").exchange(), ProblemType.BOARD_READ_ONLY)
                .jsonPath("$._links.current.href").isEqualTo(href)
                .jsonPath("$._links['arm:unlock'].href").isEqualTo(href + "/unlock");

        JsonNode unlocked = fire("unlock", 3);
        assertThat(unlocked.get("state").asString()).isEqualTo("PUBLISHED");
        client.patch().uri(href).contentType(MERGE_PATCH).header("If-Match", "\"4\"").body("{\"title\":\"Q4 review\"}")
                .exchange().expectStatus().isOk();
    }

    @Test
    void aGadgetCanBeConfiguredAndRemovedOnlyWhileItsBoardCanChange() {
        JsonNode gadget = client.post().uri("/gadgetInstance").contentType(MediaType.APPLICATION_JSON)
                .header("If-Match", "\"1\"")
                .body("{\"@type\":\"TextGadget\",\"title\":\"Notes\",\"board\":{\"id\":\"" + board.get("id").asString()
                        + "\"},\"row\":{\"id\":\"" + board.at("/rows/0/id").asString() + "\"},\"column\":0}")
                .exchange().expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(relations(gadget)).containsExactly("self", "curies", "arm:configure", "arm:remove");

        fire("publish", 2);
        fire("lock", 3);
        assertThat(relations(read(client, gadget.get("href").asString()))).containsExactly("self", "curies");
        expectProblem(client.delete().uri(gadget.get("href").asString()).header("If-Match", "\"4\"").exchange(),
                ProblemType.BOARD_READ_ONLY);
    }

    @Test
    void aTransitionTheStateDoesNotAllowIsRefusedWithTheOnesItDoes() {
        expectProblem(client.post().uri(href + "/lock").header("If-Match", "\"1\"").exchange(),
                ProblemType.TRANSITION_NOT_ALLOWED)
                .jsonPath("$.detail").isEqualTo("A DRAFT board cannot lock.")
                .jsonPath("$._links['arm:publish'].href").isEqualTo(href + "/publish");
        expectProblem(client.post().uri(href + "/publish").exchange(), ProblemType.PRECONDITION_REQUIRED);
        expectProblem(client.post().uri(href + "/publish").header("If-Match", "\"7\"").exchange(),
                ProblemType.BOARD_VERSION_CONFLICT);
    }

    @Test
    void aViewerGetsNoLinksToChangeTheBoardAndIsRefusedIfTheyTry() {
        RestTestClient bob = signedIn.as(SignedInClients.BOB);
        expectProblem(bob.post().uri(href + "/publish").header("If-Match", "\"1\"").exchange(),
                ProblemType.RESOURCE_NOT_FOUND);

        client.post().uri("/roleAssignment").contentType(MediaType.APPLICATION_JSON)
                .body("{\"user\":{\"id\":\"" + signedIn.userId(SignedInClients.BOB) + "\"},\"role\":{\"id\":\"board-viewer\"},"
                        + "\"scope\":{\"@referredType\":\"Board\",\"id\":\"" + board.get("id").asString() + "\"}}")
                .exchange().expectStatus().isCreated();
        assertThat(relations(read(bob, href))).containsExactly("self", "curies");
        expectProblem(bob.post().uri(href + "/publish").header("If-Match", "\"1\"").exchange(), ProblemType.NOT_PERMITTED);
    }

    private JsonNode fire(String transition, long version) {
        return client.post().uri(href + "/" + transition).header("If-Match", "\"" + version + "\"").exchange()
                .expectStatus().isOk().expectHeader().valueEquals("ETag", "\"" + (version + 1) + "\"")
                .expectBody(JsonNode.class).returnResult().getResponseBody();
    }

    private static JsonNode read(RestTestClient as, String path) {
        return as.get().uri(path).exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult()
                .getResponseBody();
    }

    private static List<String> relations(JsonNode resource) {
        List<String> names = new ArrayList<>();
        resource.get("_links").propertyNames().forEach(names::add);
        return names;
    }
}
