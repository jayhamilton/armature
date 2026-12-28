package com.addf.backend.armature.agent;

import java.util.List;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import static org.assertj.core.api.Assertions.assertThat;

/** When the model is offered {@code update_gadget}, over the requests the assistant is measured with. */
class WritingRequestTest {

    private static final List<BoardGadgetEntry> ON_BOARD = List.of(new BoardGadgetEntry(1L, "Release plan", "TextComponent"));

    @Test
    void everyMeasuredRequestToWriteIsOneAndNoOtherIs() {
        for (JsonNode prompt : ToolSelectionEvaluation.prompts().get("prompts")) {
            boolean write = prompt.get("group").asString().equals("write in a gadget");
            assertThat(WritingRequest.is(request(prompt.get("message").asString(), List.of())))
                    .as(prompt.get("message").asString()).isEqualTo(write);
        }
    }

    @Test
    void aGadgetIsMeantByItsTitleOrByWhatWasSaidBefore() {
        assertThat(WritingRequest.is(request("Put a summary of our visitors in Release plan", List.of()))).isTrue();
        assertThat(WritingRequest.is(request("Make it shorter", List.of(new AgentMessage("user", "Describe the board"))))).isTrue();
        assertThat(WritingRequest.is(request("Make it shorter", List.of()))).isFalse();
        assertThat(WritingRequest.is(request("Replace the text in Release plan with: Done", List.of()))).isTrue();
        assertThat(WritingRequest.is(request(null, null))).isFalse();
    }

    @Test
    void everyMeasuredRequestForAnotherBoardOnlyReshapesAndNoOtherDoes() {
        for (JsonNode prompt : ToolSelectionEvaluation.prompts().get("prompts")) {
            boolean reshapes = prompt.get("group").asString().endsWith(" change") || prompt.get("group").asString().endsWith(" changes");
            assertThat(WritingRequest.onlyReshapes(request(prompt.get("message").asString(), List.of())))
                    .as(prompt.get("message").asString()).isEqualTo(reshapes);
        }
    }

    private static AgentRequest request(String message, List<AgentMessage> history) {
        return new AgentRequest(message, null, null, ON_BOARD, history);
    }
}
