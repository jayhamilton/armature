package com.addf.backend.armature.board;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.problem.ProblemType;
import com.addf.backend.armature.problem.ProducesProblem;
import com.addf.backend.armature.tmf.PatchStrategy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Optimistic concurrency over HTTP (ADR-0021): every board, row, and gadget instance carries its
 * board's version as a strong {@code ETag}; a PATCH needs {@code If-Match}; a change made from an
 * older copy is refused with {@code 412 board-version-conflict} and changes nothing.
 */
class BoardConcurrencyApiTest extends ApiTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final MediaType MERGE_PATCH = MediaType.parseMediaType(PatchStrategy.MERGE_PATCH_JSON);

    private String boardId;
    private String rowId;

    @BeforeEach
    void board() {
        var created = client.post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\": \"Concurrency\", \"description\": \"run-%s\", \"rows\": [{\"structure\": \"two_col_equal\"}]}"
                        .formatted(UUID.randomUUID()))
                .exchange();
        created.expectHeader().valueEquals("ETag", "\"1\"");
        JsonNode board = body(created);
        boardId = board.get("id").asString();
        rowId = board.get("rows").get(0).get("id").asString();
    }

    @Test
    void readsCarryTheBoardVersionAsAStrongETag() {
        client.get().uri("/board/{id}", boardId).exchange().expectHeader().valueEquals("ETag", "\"1\"");
        client.get().uri("/board/{b}/row/{r}", boardId, rowId).exchange().expectHeader().valueEquals("ETag", "\"1\"");

        var placed = client.post().uri("/gadgetInstance").contentType(MediaType.APPLICATION_JSON)
                .body(gadget()).exchange();
        placed.expectHeader().valueEquals("ETag", "\"2\"");
        client.get().uri(body(placed).get("href").asString()).exchange().expectHeader().valueEquals("ETag", "\"2\"");
    }

    @Test
    void aPatchWithTheCurrentETagIsAppliedAndReturnsTheNextOne() {
        var patched = patchBoard("\"1\"", "{\"icon\": \"star\"}");
        patched.expectStatus().isOk().expectHeader().valueEquals("ETag", "\"2\"");
        assertThat(body(patched).get("version").asInt()).isEqualTo(2);
    }

    @Test
    void anAsteriskMeansWhateverIsThere() {
        patchBoard("*", "{\"icon\": \"star\"}").expectStatus().isOk();
    }

    @Test
    @ProducesProblem("board-version-conflict")
    void aPatchFromAnOlderCopyIsRefusedAndChangesNothing() {
        patchBoard("\"1\"", "{\"title\": \"Saved first\"}").expectStatus().isOk();

        expectProblem(patchBoard("\"1\"", "{\"title\": \"Saved second\"}"), ProblemType.BOARD_VERSION_CONFLICT)
                .jsonPath("$.detail").value(detail -> assertThat((String) detail).contains("version 2"))
                .jsonPath("$._links.current.href").isEqualTo("/board/" + boardId);

        assertThat(body(client.get().uri("/board/{id}", boardId).exchange()).get("title").asString())
                .isEqualTo("Saved first");
    }

    @Test
    void rowAndGadgetPatchesAreCheckedAgainstTheirBoardsVersion() {
        String gadgetHref = body(client.post().uri("/gadgetInstance").contentType(MediaType.APPLICATION_JSON)
                .body(gadget()).exchange()).get("href").asString();

        expectProblem(client.patch().uri(gadgetHref).contentType(MERGE_PATCH).header("If-Match", "\"1\"")
                .body("{\"column\": 1}").exchange(), ProblemType.BOARD_VERSION_CONFLICT);
        expectProblem(client.patch().uri("/board/{b}/row/{r}", boardId, rowId).contentType(MERGE_PATCH)
                .header("If-Match", "\"1\"").body("{\"structure\": \"one_col\"}").exchange(),
                ProblemType.BOARD_VERSION_CONFLICT);

        client.patch().uri(gadgetHref).contentType(MERGE_PATCH).header("If-Match", "\"2\"")
                .body("{\"column\": 1}").exchange()
                .expectStatus().isOk().expectHeader().valueEquals("ETag", "\"3\"");
    }

    @Test
    @ProducesProblem("precondition-required")
    void aPatchWithoutIfMatchIsPreconditionRequired() {
        expectProblem(client.patch().uri("/board/{id}", boardId).contentType(MERGE_PATCH)
                .body("{\"icon\": \"star\"}").exchange(), ProblemType.PRECONDITION_REQUIRED);
        expectProblem(client.patch().uri("/board/{b}/row/{r}", boardId, rowId).contentType(MERGE_PATCH)
                .body("{\"structure\": \"one_col\"}").exchange(), ProblemType.PRECONDITION_REQUIRED);
    }

    @Test
    void deleteAndPostHonorIfMatchWhenSentAndWorkWithoutIt() {
        expectProblem(client.post().uri("/board/{id}/row", boardId).contentType(MediaType.APPLICATION_JSON)
                .header("If-Match", "\"7\"").body("{\"structure\": \"one_col\"}").exchange(),
                ProblemType.BOARD_VERSION_CONFLICT);
        client.post().uri("/board/{id}/row", boardId).contentType(MediaType.APPLICATION_JSON)
                .body("{\"structure\": \"one_col\"}").exchange().expectStatus().isCreated();

        expectProblem(client.delete().uri("/board/{id}", boardId).header("If-Match", "\"1\"").exchange(),
                ProblemType.BOARD_VERSION_CONFLICT);
        client.delete().uri("/board/{id}", boardId).header("If-Match", "\"2\"").exchange()
                .expectStatus().isNoContent();
    }

    private RestTestClient.ResponseSpec patchBoard(String ifMatch, String patch) {
        return client.patch().uri("/board/{id}", boardId).contentType(MERGE_PATCH).header("If-Match", ifMatch)
                .body(patch).exchange();
    }

    private String gadget() {
        return """
                {"@type": "BarChartGadget", "title": "Usage", "board": {"id": "%s"}, "row": {"id": "%s"}}
                """.formatted(boardId, rowId);
    }

    private static JsonNode body(RestTestClient.ResponseSpec response) {
        return JSON.readTree(response.expectBody(String.class).returnResult().getResponseBody());
    }
}
