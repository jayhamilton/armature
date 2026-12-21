package com.addf.backend.armature.board;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.problem.ProblemType;
import com.addf.backend.armature.problem.ProducesProblem;

import tools.jackson.databind.JsonNode;

/**
 * {@code /boardComposition} (SPEC-INC-03, 03a): a whole board proposed, shown as a diff, applied in one
 * change, and undone; links offered only when the state and {@code AccessPolicy} allow them.
 */
class BoardCompositionApiTest extends ApiTest {

    private static final String NEW_SALES_BOARD = """
            {"proposal":{"title":"Sales overview","rows":[
              {"structure":"two_col_equal","gadgets":[
                {"@type":"NumberCardComponent","title":"Revenue","column":0},
                {"@type":"LineChartComponent","title":"Trend","column":1}]},
              {"structure":"one_col","gadgets":[{"@type":"TableComponent","title":"Top accounts"}]}]}}""";

    @Test
    void oneRequestProposesAWholeBoardThatIsAppliedInOneStepAndUndone() {
        JsonNode proposed = propose(client, NEW_SALES_BOARD);
        assertThat(proposed.get("state").asString()).isEqualTo("PROPOSED");
        assertThat(proposed.get("newBoard").asBoolean()).isTrue();
        assertThat(proposed.findValuesAsString("op")).containsExactly("addRow", "addRow", "addGadget", "addGadget",
                "addGadget");
        assertThat(relations(proposed)).containsExactly("self", "curies", "arm:apply", "arm:reject");
        String boardHref = proposed.at("/board/href").asString();
        client.get().uri(boardHref).exchange().expectStatus().isNotFound();

        JsonNode applied = fire(client, proposed, "apply");
        assertThat(applied.get("state").asString()).isEqualTo("APPLIED");
        assertThat(applied.get("appliedVersion").asLong()).isEqualTo(1);
        assertThat(relations(applied)).containsExactly("self", "curies", "arm:board", "arm:undo");
        JsonNode board = read(boardHref);
        assertThat(board.get("title").asString()).isEqualTo("Sales overview");
        assertThat(board.get("state").asString()).isEqualTo("DRAFT");
        assertThat(board.at("/rows/0/columns/1/gadgetInstance/0/@type").asString()).isEqualTo("LineChartComponent");
        assertThat(board.at("/rows/1/columns/0/gadgetInstance")).hasSize(1);

        JsonNode undone = fire(client, applied, "undo");
        assertThat(undone.get("state").asString()).isEqualTo("UNDONE");
        assertThat(relations(undone)).containsExactly("self", "curies");
        client.get().uri(boardHref).exchange().expectStatus().isNotFound();
    }

    @Test
    void reshapingAnExistingBoardKeepsWhatTheProposalNamesAndUndoPutsItBack() {
        JsonNode board = createBoardWithNotes();
        String rowId = board.at("/rows/0/id").asString();
        String notesId = board.at("/rows/0/columns/0/gadgetInstance/0/id").asString();
        JsonNode proposed = propose(client, """
                {"board":{"id":"%s"},"proposal":{"title":"Ops, reshaped","rows":[
                  {"id":"%s","structure":"two_col_equal","gadgets":[
                    {"@type":"BarChartComponent","title":"Tickets","column":0},
                    {"id":"%s","@type":"TextComponent","title":"Notes","column":1}]}]}}"""
                .formatted(board.get("id").asString(), rowId, notesId));
        assertThat(proposed.get("baseVersion").asLong()).isEqualTo(2);
        assertThat(proposed.findValuesAsString("op")).containsExactlyInAnyOrder("retitleBoard", "changeRowLayout",
                "addGadget", "moveGadget");

        JsonNode applied = fire(client, proposed, "apply");
        JsonNode reshaped = read(board.get("href").asString());
        assertThat(reshaped.get("version").asLong()).isEqualTo(3);
        assertThat(reshaped.get("title").asString()).isEqualTo("Ops, reshaped");
        assertThat(reshaped.at("/rows/0/columns/1/gadgetInstance/0/id").asString()).isEqualTo(notesId);

        fire(client, applied, "undo");
        JsonNode restored = read(board.get("href").asString());
        assertThat(restored.get("version").asLong()).isEqualTo(4);
        assertThat(restored.get("title").asString()).isEqualTo("Ops");
        assertThat(restored.at("/rows/0/structure").asString()).isEqualTo("one_col");
        assertThat(restored.at("/rows/0/columns/0/gadgetInstance")).hasSize(1);
        assertThat(restored.at("/rows/0/columns/0/gadgetInstance/0/id").asString()).isEqualTo(notesId);
    }

    @Test
    @ProducesProblem("composition-out-of-date")
    void aBoardChangedAfterTheProposalIsNotOverwritten() {
        JsonNode board = createBoardWithNotes();
        JsonNode proposed = propose(client, "{\"board\":{\"id\":\"" + board.get("id").asString()
                + "\"},\"proposal\":{\"title\":\"Empty\",\"rows\":[]}}");
        client.patch().uri(board.get("href").asString()).contentType(MediaType.valueOf("application/merge-patch+json"))
                .header("If-Match", "\"2\"").body("{\"title\":\"Someone else\"}").exchange().expectStatus().isOk();

        expectProblem(client.post().uri(proposed.get("href").asString() + "/apply").exchange(),
                ProblemType.COMPOSITION_OUT_OF_DATE)
                .jsonPath("$._links.current.href").isEqualTo(board.get("href").asString())
                .jsonPath("$._links['arm:reject'].href").isEqualTo(proposed.get("href").asString() + "/reject");
        assertThat(read(board.get("href").asString()).at("/rows/0/columns/0/gadgetInstance")).hasSize(1);

        JsonNode rejected = fire(client, proposed, "reject");
        assertThat(rejected.get("state").asString()).isEqualTo("REJECTED");
        expectProblem(client.post().uri(proposed.get("href").asString() + "/apply").exchange(),
                ProblemType.TRANSITION_NOT_ALLOWED).jsonPath("$.detail").isEqualTo("A REJECTED composition cannot be applied.");
    }

    @Test
    void aCompositionIsItsAuthorsAndProposingNeedsEdit() {
        JsonNode board = createBoardWithNotes();
        JsonNode proposed = propose(client, NEW_SALES_BOARD);
        RestTestClient bob = signedIn.as(SignedInClients.BOB);
        expectProblem(bob.get().uri(proposed.get("href").asString()).exchange(), ProblemType.RESOURCE_NOT_FOUND);
        expectProblem(bob.post().uri(proposed.get("href").asString() + "/apply").exchange(), ProblemType.RESOURCE_NOT_FOUND);
        assertThat(bob.get().uri("/boardComposition").exchange().expectStatus().isOk().expectBody(JsonNode.class)
                .returnResult().getResponseBody().findValuesAsString("id")).doesNotContain(proposed.get("id").asString());

        String forAlicesBoard = "{\"board\":{\"id\":\"" + board.get("id").asString() + "\"},\"proposal\":{\"title\":\"Mine\"}}";
        expectProblem(bob.post().uri("/boardComposition").contentType(MediaType.APPLICATION_JSON).body(forAlicesBoard)
                .exchange(), ProblemType.RESOURCE_NOT_FOUND);
        client.post().uri("/roleAssignment").contentType(MediaType.APPLICATION_JSON)
                .body("{\"user\":{\"id\":\"" + signedIn.userId(SignedInClients.BOB) + "\"},\"role\":{\"id\":\"board-viewer\"},"
                        + "\"scope\":{\"@referredType\":\"Board\",\"id\":\"" + board.get("id").asString() + "\"}}")
                .exchange().expectStatus().isCreated();
        expectProblem(bob.post().uri("/boardComposition").contentType(MediaType.APPLICATION_JSON).body(forAlicesBoard)
                .exchange(), ProblemType.NOT_PERMITTED);
        signedIn.anonymous().get().uri("/boardComposition").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void aProposalWithUnknownIdsOrLayoutsIsRefusedWithPointers() {
        expectProblem(client.post().uri("/boardComposition").contentType(MediaType.APPLICATION_JSON)
                .body("{\"proposal\":{\"title\":\"Bad\",\"rows\":[{\"id\":\"nope\",\"structure\":\"wide\"}]}}").exchange(),
                ProblemType.INVALID_REQUEST)
                .jsonPath("$.errors[0].pointer").isEqualTo("/proposal/rows/0/structure")
                .jsonPath("$.errors[1].pointer").isEqualTo("/proposal/rows/0/id");
    }

    /** Ops, owned by Alice: one one_col row holding a Notes text gadget, at version 2. */
    private JsonNode createBoardWithNotes() {
        JsonNode board = client.post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"Ops\",\"rows\":[{\"structure\":\"one_col\"}]}")
                .exchange().expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
        client.post().uri("/gadgetInstance").contentType(MediaType.APPLICATION_JSON).header("If-Match", "\"1\"")
                .body("{\"@type\":\"TextComponent\",\"title\":\"Notes\",\"board\":{\"id\":\"" + board.get("id").asString()
                        + "\"},\"row\":{\"id\":\"" + board.at("/rows/0/id").asString() + "\"},\"column\":0}")
                .exchange().expectStatus().isCreated();
        return read(board.get("href").asString());
    }

    private JsonNode propose(RestTestClient as, String body) {
        return as.post().uri("/boardComposition").contentType(MediaType.APPLICATION_JSON).body(body)
                .exchange().expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
    }

    private JsonNode fire(RestTestClient as, JsonNode composition, String transition) {
        return as.post().uri(composition.at("/_links/arm:" + transition + "/href").asString())
                .exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
    }

    private JsonNode read(String href) {
        return client.get().uri(href).exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult()
                .getResponseBody();
    }

    private static List<String> relations(JsonNode resource) {
        List<String> names = new ArrayList<>();
        resource.get("_links").propertyNames().forEach(names::add);
        return names;
    }
}
