package com.addf.backend.armature.a2a;

import java.util.ArrayList;
import java.util.List;

import com.addf.backend.armature.agent.AgentService;
import com.addf.backend.armature.agent.AgentUiPart;
import com.addf.backend.armature.answer.AnswerService;
import com.addf.backend.armature.board.BoardCompositionService;
import com.addf.backend.armature.identity.ActingAs;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A request in words (SPEC-INC-08, 08c): a peer that sends text instead of a skill's data part is answered by the
 * assistant, with the same prompt and tools a person gets, acting as the person and capped by the peer's grant. What
 * the turn proposed or answered becomes the same artifacts a skill hands back, and the reply is the summary.
 */
@Component
class RequestInWords {

    private static final Logger log = LoggerFactory.getLogger(RequestInWords.class);
    private static final int MAX_SUMMARY = 300;

    private final AgentService assistant;
    private final BoardCompositionService compositions;
    private final AnswerService answers;
    private final A2aArtifacts artifacts;
    private final JsonMapper json;

    RequestInWords(AgentService assistant, BoardCompositionService compositions, AnswerService answers,
            A2aArtifacts artifacts, JsonMapper json) {
        this.assistant = assistant;
        this.compositions = compositions;
        this.answers = answers;
        this.artifacts = artifacts;
        this.json = json;
    }

    /**
     * @param skill the skill the message named, or null; it is added to the prompt as the peer's goal
     */
    SkillResult answer(Actor actor, String text, String skill) {
        String hint = "This request comes from another organization's agent, acting for the person. Nobody sees a "
                + "panel: whatever you propose or answer is handed to that agent as data, and your reply is its summary."
                + (skill == null ? "" : " The agent asked for the '" + skill + "' skill.");
        AgentService.AssistantTurn turn;
        try {
            turn = assistant.run(text, actor, hint);
        } catch (ProblemException problem) {
            throw problem;
        } catch (RuntimeException unavailable) {
            log.warn("The assistant could not answer an A2A request in words", unavailable);
            throw new ProblemException(ProblemType.INTERNAL_ERROR, "Armature's assistant could not answer this request "
                    + "in words just now. Send the skill's input as a data part instead; the agent card shows each "
                    + "skill's input.");
        }
        List<SkillResult.Output> outputs = new ArrayList<>();
        for (AgentUiPart part : turn.parts()) {
            outputs.addAll(artifacts(actor, part));
        }
        String reply = turn.reply().strip();
        outputs.add(SkillResult.Output.text("summary", reply.isEmpty() ? "The assistant had nothing to add." : reply));
        return new SkillResult(outputs, reply.length() > MAX_SUMMARY ? reply.substring(0, MAX_SUMMARY) + "..." : reply);
    }

    /** A proposal becomes {@code board} and {@code composition}, an answer {@code gadget}; other parts add nothing. */
    private List<SkillResult.Output> artifacts(Actor actor, AgentUiPart part) {
        if (part.payload() == null || part.componentType() == null) {
            return List.of();
        }
        JsonNode payload = json.readTree(part.payload());
        String id = payload.path("id").asString();
        return switch (part.componentType()) {
            case "board-composition" -> artifacts.composition(actor, compositions.composition(actor, id));
            case "answer" -> List.of(artifacts.gadget(actor, ActingAs.actor(actor, () -> answers.answer(actor, id))));
            default -> List.of();
        };
    }
}
