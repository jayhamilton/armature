package com.addf.backend.armature.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.agent.AgentTools.ComposedGadget;
import com.addf.backend.armature.agent.AgentTools.ComposedRow;
import com.addf.backend.armature.board.BoardComposition;
import com.addf.backend.armature.board.BoardCompositionService;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.SignedInClients;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The assistant's tools on real state (SPEC-INC-03, 03b), called as the model would call them: they
 * read and propose as the signed in person, and every refusal comes back as text the model can explain.
 */
class AgentToolsTest extends ApiTest {

    @Autowired
    AgentTools tools;

    @Autowired
    BoardCompositionService compositions;

    @Autowired
    ActorResolver actors;

    @Autowired
    JsonMapper json;

    private Actor alice;
    private AgentToolCallRecorder recorder;
    private JsonNode board;

    @BeforeEach
    void aliceHasABoardWithNotes() {
        alice = actor(SignedInClients.ALICE);
        recorder = new AgentToolCallRecorder();
        board = client.post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"Agent ops\",\"rows\":[{\"structure\":\"one_col\"}]}")
                .exchange().expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
        client.post().uri("/gadgetInstance").contentType(MediaType.APPLICATION_JSON).header("If-Match", "\"1\"")
                .body("{\"@type\":\"TextComponent\",\"title\":\"Notes\",\"board\":{\"id\":\"" + board.get("id").asString()
                        + "\"},\"row\":{\"id\":\"" + board.at("/rows/0/id").asString() + "\"},\"column\":0,"
                        + "\"properties\":{\"gadget\":{\"componentType\":\"TextComponent\",\"title\":\"Notes\"}}}")
                .exchange().expectStatus().isCreated();
    }

    @Test
    void navigatingStartsFromTheBoardsAndFollowsAnHref() {
        JsonNode list = json.readTree(tools.navigateBoards(null, context(alice)));
        assertThat(list.findValuesAsString("title")).contains("Agent ops");
        assertThat(list.get("gadgetTypes").get(0).asString()).startsWith("BarChartComponent (comparison)");

        JsonNode read = json.readTree(tools.navigateBoards(board.get("href").asString(), context(alice)));
        assertThat(read.at("/rows/0/gadgets/0/title").asString()).isEqualTo("Notes");
        assertThat(read.at("/links/arm:configure").asString()).isEqualTo(board.get("href").asString());
        assertThat(read.get("canCompose").asBoolean()).isTrue();
        assertThat(recorder.toolCalls()).extracting(ToolCall::name).containsExactly("navigate_boards", "navigate_boards");
    }

    @Test
    void composingANewBoardProposesItWithGadgetsTheHostsCanShow() {
        String answer = tools.composeBoard(null, "Sales", null, List.of(new ComposedRow(null, "two_col_equal", List.of(
                new ComposedGadget(null, "NumberCardComponent", "Revenue", 0, null),
                new ComposedGadget(null, "LineChartComponent", "Trend", 1, Map.of("subtitle", "Monthly", "nonsense", 1))))),
                context(alice));

        assertThat(answer).startsWith("Proposed /boardComposition/").contains("addGadget 'Revenue'");
        assertThat(recorder.parts()).singleElement().satisfies(part -> assertThat(part.componentType())
                .isEqualTo("board-composition"));
        BoardComposition composition = compositions.compositions(alice).getFirst();
        assertThat(composition.state().name()).isEqualTo("PROPOSED");
        @SuppressWarnings("unchecked")
        Map<String, Object> trend = (Map<String, Object>) composition.proposal().rows().getFirst().gadgets().get(1)
                .properties().get("gadget");
        assertThat(trend).containsEntry("componentType", "LineChartComponent").containsEntry("title", "Trend")
                .doesNotContainKey("instanceId");
        assertThat(json.writeValueAsString(trend)).contains("\"key\":\"subtitle\"").contains("Monthly")
                .doesNotContain("nonsense");

        assertThat(tools.composeBoard(null, "Again", null, List.of(), context(alice))).startsWith("Not proposing again");
    }

    @Test
    void reshapingKeepsAGadgetsSettingsWhenTheProposalOnlyMovesIt() {
        JsonNode read = json.readTree(tools.navigateBoards(board.get("href").asString(), context(alice)));
        String notes = read.at("/rows/0/gadgets/0/id").asString();
        String answer = tools.composeBoard(board.get("id").asString(), "Agent ops", null, List.of(
                new ComposedRow(null, "one_col", List.of(new ComposedGadget(null, "TableComponent", "Open tickets", 0, null))),
                new ComposedRow(read.at("/rows/0/id").asString(), "one_col",
                        List.of(new ComposedGadget(notes, null, "Notes", 0, null)))), context(alice));

        assertThat(answer).contains("addRow").contains("addGadget 'Open tickets'").doesNotContain("changeGadget");
    }

    @Test
    void refusalsComeBackAsTextTheModelCanExplain() {
        assertThat(tools.navigateBoards(null, context(null))).contains("not signed in");
        assertThat(tools.composeBoard(null, "Bad", null, List.of(new ComposedRow(null, "one_col",
                List.of(new ComposedGadget(null, "SparklineComponent", "Spark", 0, null)))), context(alice)))
                .startsWith("There is no gadget type 'SparklineComponent'").contains("TableComponent (detail)");
        assertThat(tools.navigateBoards("/board/no-such-board", context(alice)))
                .startsWith("Refused:").contains("/help/problems/resource-not-found");
        Actor carol = actor(SignedInClients.CAROL);
        assertThat(tools.composeBoard(board.get("id").asString(), "Mine now", null, List.of(), context(carol)))
                .contains("resource-not-found");
    }

    @Test
    void helpIsFoundByTheWordsOfTheQuestion() {
        JsonNode locked = json.readTree(tools.searchHelp("Why can't I change this board? It is locked.", context(alice)));
        assertThat(locked.at("/pages/0/href").asString()).isEqualTo("/help/problems/board-read-only");
        JsonNode stale = json.readTree(tools.searchHelp("What does a 412 mean?", context(alice)));
        assertThat(stale.at("/pages/0/href").asString()).isEqualTo("/help/problems/board-version-conflict");
        assertThat(tools.searchHelp("hello", context(alice))).startsWith("No help page matches");
    }

    @Test
    void answeringWithDataNamesAViewAndRefusesWhatItCannotDo() {
        assertThat(tools.answerWithGadget("Is my fiber up?", "fiber-connection", null, null, context(null)))
                .contains("not signed in");
        assertThat(tools.answerWithGadget("Is my fiber up?", "fiber-health", null, null, context(alice)))
                .startsWith("There is no data view 'fiber-health'").contains("fiber-connection: ");
        assertThat(tools.answerWithGadget("Is my fiber up?", "fiber-connection", null, "PieChart", context(alice)))
                .startsWith("There is no gadget type 'PieChart'");
        assertThat(recorder.parts()).isEmpty();
    }

    private ToolContext context(Actor actor) {
        Map<String, Object> context = new HashMap<>();
        context.put(AgentTools.RECORDER_KEY, recorder);
        if (actor != null) {
            context.put(AgentTools.ACTOR_KEY, actor);
        }
        return new ToolContext(context);
    }

    private Actor actor(String email) {
        return actors.resolve(signedIn.userId(email), Map.of()).orElseThrow();
    }
}
