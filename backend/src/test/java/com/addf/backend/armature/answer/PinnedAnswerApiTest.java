package com.addf.backend.armature.answer;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.Map;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.board.ExpectedVersion;
import com.addf.backend.armature.board.GadgetInstance;
import com.addf.backend.armature.identity.ActingAs;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.problem.ProblemType;
import com.addf.backend.armature.problem.ProducesProblem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

/**
 * Pinning answers and pinned answers (SPEC-INC-05, 05b): a pin puts the answer's gadget on a board and
 * keeps the answer current through that gadget's own data source; the links say what may be done now.
 */
class PinnedAnswerApiTest extends ApiTest {

    @Autowired
    AnswerService answers;

    @Autowired
    BoardService boards;

    @Autowired
    ActorResolver actors;

    private Actor alice;
    private String boardId;

    @BeforeEach
    void aliceHasABoard() {
        alice = actors.resolve(signedIn.userId(SignedInClients.ALICE), Map.of()).orElseThrow();
        boardId = body(client.post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"Pins\",\"rows\":[{\"structure\":\"one_col\"}]}").exchange()).get("id").asString();
    }

    @Test
    @ProducesProblem("answer-already-pinned")
    void pinningPutsTheAnswersGadgetOnTheBoardOnce() {
        Answer answer = answers.answer(alice, "How many tickets are open?", gadget(7));
        assertThat(read("/answer/" + answer.id()).at("/_links/arm:pin/href").asString())
                .isEqualTo("/answer/" + answer.id() + "/pin");

        JsonNode pinned = pin(answer, boardId);
        assertThat(pinned.get("@type").asString()).isEqualTo("PinnedAnswer");
        assertThat(pinned.get("state").asString()).isEqualTo("FRESH");
        assertThat(pinned.at("/value/count").asInt()).isEqualTo(7);
        assertThat(pinned.at("/board/id").asString()).isEqualTo(boardId);
        assertThat(pinned.at("/_links/arm:board/href").asString()).isEqualTo("/board/" + boardId);
        assertThat(pinned.at("/_links/arm:gadgetInstance/href").asString()).isEqualTo(pinned.at("/gadgetInstance/href").asString());
        assertThat(pinned.at("/_links/arm:refresh/href").asString()).isEqualTo(pinned.get("href").asString() + "/refresh");

        JsonNode gadget = read(pinned.at("/gadgetInstance/href").asString());
        assertThat(gadget.get("@type").asString()).isEqualTo("NumberCardComponent");
        assertThat(gadget.at("/properties/dataSource/@type").asString()).isEqualTo("StaticJsonSource");
        assertThat(read("/board/" + boardId).get("rows")).hasSize(2);

        JsonNode after = read("/answer/" + answer.id());
        assertThat(after.at("/_links/arm:pin").isMissingNode()).isTrue();
        assertThat(after.at("/_links/arm:pinnedAnswer/href").asString()).isEqualTo(pinned.get("href").asString());
        expectProblem(client.post().uri("/answer/" + answer.id() + "/pin").exchange(), ProblemType.ANSWER_ALREADY_PINNED)
                .jsonPath("$._links.pinnedAnswer.href").isEqualTo(pinned.get("href").asString());
    }

    @Test
    void aRefreshReadsThePinnedGadgetsDataSourceAgain() {
        JsonNode pinned = pin(answers.answer(alice, "How many tickets are open?", gadget(7)), boardId);
        setSource(pinned, Map.of("@type", "StaticJsonSource", "value", Map.of("count", 9)));

        JsonNode refreshed = body(client.post().uri(pinned.get("href").asString() + "/refresh").exchange());
        assertThat(refreshed.get("state").asString()).isEqualTo("FRESH");
        assertThat(refreshed.at("/value/count").asInt()).isEqualTo(9);
        assertThat(refreshed.get("version").asLong()).isEqualTo(3);
        assertThat(read("/pinnedAnswer?fields=state").get(0).get("id").asString()).isNotBlank();
    }

    @Test
    void aRefreshThatCannotReadTheDataFailsAndKeepsTheLastValue() {
        JsonNode pinned = pin(answers.answer(alice, "How many tickets are open?", gadget(7)), boardId);
        setSource(pinned, Map.of("@type", "NoSuchSource"));

        JsonNode failed = body(client.post().uri(pinned.get("href").asString() + "/refresh").exchange());
        assertThat(failed.get("state").asString()).isEqualTo("FAILED");
        assertThat(failed.at("/failure/type").asString()).isEqualTo("data-source-invalid");
        assertThat(failed.at("/value/count").asInt()).isEqualTo(7);
        assertThat(failed.at("/_links/arm:refresh").isMissingNode()).isFalse();
    }

    @Test
    void removingThePinnedGadgetUnpinsTheAnswer() {
        Answer answer = answers.answer(alice, "How many tickets are open?", gadget(7));
        JsonNode pinned = pin(answer, boardId);
        client.delete().uri(pinned.at("/gadgetInstance/href").asString()).exchange().expectStatus().isNoContent();

        client.post().uri(pinned.get("href").asString() + "/refresh").exchange().expectStatus().isNotFound();
        assertThat(read("/answer/" + answer.id()).at("/_links/arm:pin").isMissingNode()).isFalse();
    }

    @Test
    void withoutABoardAnswersGoToTheBoardLastPinnedToOrANewOne() {
        JsonNode first = pin(answers.answer(alice, "First?", gadget(1)), null);
        JsonNode board = read(first.at("/board/href").asString());
        assertThat(board.get("title").asString()).isEqualTo(PinnedAnswerService.DEFAULT_BOARD);

        JsonNode second = pin(answers.answer(alice, "Second?", gadget(2)), null);
        assertThat(second.at("/board/id").asString()).isEqualTo(first.at("/board/id").asString());
    }

    @Test
    void aLockedBoardOrSomeoneElsesAnswerCannotBePinned() {
        client.post().uri("/board/" + boardId + "/publish").header("If-Match", "\"1\"").exchange().expectStatus().isOk();
        client.post().uri("/board/" + boardId + "/lock").header("If-Match", "\"2\"").exchange().expectStatus().isOk();
        Answer answer = answers.answer(alice, "How many tickets are open?", gadget(7));
        expectProblem(client.post().uri("/answer/" + answer.id() + "/pin").contentType(MediaType.APPLICATION_JSON)
                .body("{\"board\":{\"id\":\"" + boardId + "\"}}").exchange(), ProblemType.BOARD_READ_ONLY);
        signedIn.as(SignedInClients.BOB).post().uri("/answer/" + answer.id() + "/pin").exchange()
                .expectStatus().isNotFound();
    }

    private JsonNode pin(Answer answer, String board) {
        var request = client.post().uri("/answer/" + answer.id() + "/pin");
        var response = board == null ? request.exchange() : request.contentType(MediaType.APPLICATION_JSON)
                .body("{\"board\":{\"id\":\"" + board + "\"}}").exchange();
        return response.expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
    }

    /** Changes the pinned gadget's data source on the server, as a person editing it would. */
    private void setSource(JsonNode pinned, Map<String, Object> source) {
        ActingAs.actor(alice, () -> {
            GadgetInstance gadget = boards.gadgetInstance(alice, pinned.at("/gadgetInstance/id").asString()).gadget();
            Map<String, Object> properties = new LinkedHashMap<>(gadget.properties());
            properties.put("dataSource", source);
            return boards.updateGadgetInstance(alice, new GadgetInstance(gadget.id(), gadget.type(), gadget.title(),
                    gadget.rowId(), gadget.column(), gadget.order(), properties), ExpectedVersion.any());
        });
    }

    private JsonNode read(String href) {
        return body(client.get().uri(href).exchange());
    }

    private static JsonNode body(org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec response) {
        return response.expectStatus().is2xxSuccessful().expectBody(JsonNode.class).returnResult().getResponseBody();
    }

    private static AnswerGadget gadget(int count) {
        return new AnswerGadget("NumberCardComponent", "Open tickets", Map.of(
                "gadget", Map.of("componentType", "NumberCardComponent", "title", "Open tickets"),
                "dataSource", Map.of("@type", "StaticJsonSource", "value", Map.of("count", count))));
    }
}
