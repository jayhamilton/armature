package com.addf.backend.armature.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.datasource.DataViewCatalog;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.SignedInClients;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps {@link ToolSelectionEvaluation} able to run (SPEC-INC-13, 13b). The evaluation needs a model, so no build
 * runs it, and it had stopped working without anyone noticing: this checks its scoring, its prompts, and its board.
 */
class ToolSelectionScoreTest extends ApiTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Set<String> TOOLS = Set.of("navigate_boards", "compose_board", "search_help", "update_gadget",
            "answer_with_gadget", "status_map_list_incidents", "status_map_show_status_map");

    @Autowired
    DataViewCatalog views;

    @Autowired
    com.addf.backend.armature.board.BoardService boards;

    @Autowired
    ActorResolver actors;

    @Test
    void aRunIsRightWhenEveryStepIsTakenAndNothingElseIsCalled() {
        JsonNode prompt = JSON.readTree("""
                {"steps":[["answer_with_gadget:hosting"],["answer_with_gadget:engineers","list"]],
                 "allow":["answer_with_gadget:bill"],"says":[["down","cut"]]}""");
        assertThat(score(prompt, "It is DOWN.", "answer_with_gadget:hosting", "list"))
                .isEqualTo(new ToolSelectionScore(true, true, true));
        assertThat(score(prompt, "All well.", "answer_with_gadget:hosting", "answer_with_gadget:engineers", "answer_with_gadget:bill"))
                .isEqualTo(new ToolSelectionScore(true, true, false));
        assertThat(score(prompt, "Slow.", "answer_with_gadget:hosting").right()).as("a step is missing").isFalse();
        assertThat(score(prompt, "Slow.", "answer_with_gadget:hosting", "list", "compose_board").right())
                .as("a tool nobody asked for").isFalse();
        assertThat(score(prompt, "Slow.", "answer_with_gadget:hosting", "list", "answer_with_gadget:servers").right())
                .as("a view nobody asked for").isFalse();
    }

    @Test
    void aPromptWithToolSetsAcceptsAnyListedSetAndNullHasNoRightAnswer() {
        JsonNode prompt = JSON.readTree("{\"expected\":{\"old\":null,\"new\":[[\"a\"],[]]}}");
        assertThat(ToolSelectionScore.of(prompt, "new", List.of("a", "a"), "").right()).isTrue();
        assertThat(ToolSelectionScore.of(prompt, "new", List.of(), "").right()).isTrue();
        assertThat(ToolSelectionScore.of(prompt, "new", List.of("a", "b"), "").right()).isFalse();
        assertThat(ToolSelectionScore.of(prompt, "old", List.of("a"), "").achievable()).isFalse();
    }

    @Test
    void everyPromptNamesToolsAndDataViewsThatExist() {
        Set<String> ids = new HashSet<>();
        for (JsonNode prompt : ToolSelectionEvaluation.prompts().get("prompts")) {
            String id = prompt.get("id").asString();
            assertThat(ids.add(id)).as(id + " is used once").isTrue();
            assertThat(prompt.path("group").asString("")).as(id + " has a group").isNotBlank();
            assertThat(prompt.has("steps") != prompt.has("expected")).as(id + " has steps or expected").isTrue();
            prompt.path("steps").forEach(step -> check(id, step));
            check(id, prompt.path("allow"));
            prompt.at("/expected/inc03").forEach(option -> check(id, option));
        }
    }

    @Test
    void theBoardThePromptsAreAskedAboutCanBeMade() {
        Actor alice = actors.resolve(signedIn.userId(SignedInClients.ALICE), Map.of()).orElseThrow();
        assertThat(ToolSelectionEvaluation.salesBoard(boards, alice, ToolSelectionEvaluation.prompts().get("request"))
                .gadgets()).hasSize(4);
    }

    private void check(String id, JsonNode calls) {
        for (String call : ToolSelectionScore.strings(calls)) {
            assertThat(TOOLS).as(id).contains(ToolSelectionScore.tool(call));
            if (call.contains(":")) {
                assertThat(views.view(call.substring(call.indexOf(':') + 1))).as(id + ": " + call).isPresent();
            }
        }
    }

    private static ToolSelectionScore score(JsonNode prompt, String reply, String... calls) {
        return ToolSelectionScore.of(prompt, "any", List.of(calls), reply);
    }
}
