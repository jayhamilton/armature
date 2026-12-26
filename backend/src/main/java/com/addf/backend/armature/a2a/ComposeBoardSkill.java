package com.addf.backend.armature.a2a;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.agent.AgentActions;
import com.addf.backend.armature.agent.AgentTools.ComposedRow;
import com.addf.backend.armature.board.BoardComposition;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Permission;
import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;
import io.a2a.spec.AgentSkill;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code compose-board}: proposes a whole board, new or reshaped, exactly as the assistant's {@code compose_board}
 * tool does, and applies it at once when the request says {@code apply} (SPEC-INC-08, decision 4).
 *
 * <p>Artifacts: {@code board} (the board as it would look, or as it is once applied), {@code composition} (the
 * proposal's state, its changes, and the links the person may follow: apply, reject, board), and a sentence.
 */
@Component
class ComposeBoardSkill implements SkillHandler {

    static final String ID = "compose-board";

    private static final TypeReference<List<ComposedRow>> ROWS = new TypeReference<>() {
    };

    private final AgentActions actions;
    private final A2aArtifacts artifacts;
    private final JsonMapper json;

    ComposeBoardSkill(AgentActions actions, A2aArtifacts artifacts, JsonMapper json) {
        this.actions = actions;
        this.artifacts = artifacts;
        this.json = json;
    }

    @Override
    public AgentSkill skill() {
        return new AgentSkill(ID, "Compose a board",
                "Proposes a whole board for the person: a new one, or a new shape for one of theirs (boardId), with "
                        + "every row and gadget as it should be. Returns the board as JSON and the links to apply or "
                        + "reject it; with apply true it is applied at once, when the person may change the board.",
                List.of("board", "dashboard", "compose"),
                List.of("A billing board for my customer: the balance, the last invoices, and payments by month",
                        """
                        {"skill":"compose-board","title":"Billing","rows":[{"layout":"two_col_equal","gadgets":\
                        [{"type":"NumberCardComponent","title":"Balance","column":0},\
                        {"type":"BarChartComponent","title":"Payments by month","column":1}]}],"apply":true}"""),
                List.of("application/json"), List.of("application/json", "text/plain"), null);
    }

    @Override
    public List<Permission> scopes() {
        return List.of(Permission.AGENT_COMPOSE);
    }

    /** Applying changes a board, or makes one, so the peer needs {@code board:edit} as well. */
    @Override
    public List<Permission> peerNeeds(Map<String, Object> input) {
        return Boolean.TRUE.equals(input.get("apply")) ? List.of(Permission.AGENT_COMPOSE, Permission.BOARD_EDIT)
                : scopes();
    }

    @Override
    public SkillResult handle(Actor actor, Map<String, Object> data) {
        SkillInput input = new SkillInput(ID, data);
        String title = input.required("title");
        List<ComposedRow> rows = rows(input);
        BoardComposition composition = actions.compose(actor, input.optional("boardId"), title,
                input.optional("description"), rows).composition();
        boolean applied = false;
        if (input.flag("apply")) {
            composition = actions.apply(actor, composition.id());
            applied = true;
        }
        String summary = applied
                ? "Applied: the board \"" + title + "\" " + (composition.newBoard() ? "was created" : "was reshaped")
                        + " with " + composition.changes().size() + " changes."
                : "Proposed " + composition.changes().size() + " changes to " + (composition.newBoard()
                        ? "a new board \"" + title + "\"" : "the board \"" + title + "\"")
                        + ". Nothing changes until the person applies it.";
        List<SkillResult.Output> outputs = new ArrayList<>(artifacts.composition(actor, composition));
        outputs.add(SkillResult.Output.text("summary", summary));
        return new SkillResult(outputs, summary);
    }

    private List<ComposedRow> rows(SkillInput input) {
        List<Map<String, Object>> rows = input.objects("rows");
        if (rows.isEmpty()) {
            throw new ProblemException(ProblemType.INVALID_REQUEST, ID + " needs 'rows': at least one row, each with "
                    + "its gadgets.");
        }
        try {
            return json.convertValue(rows, ROWS);
        } catch (RuntimeException wrongShape) {
            throw new ProblemException(ProblemType.INVALID_REQUEST, ID + "'s 'rows' must each be { \"layout\", "
                    + "\"gadgets\": [{ \"type\", \"title\", \"column\", \"values\" }] }.");
        }
    }
}
