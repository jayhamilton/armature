package com.addf.backend.armature.a2a;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.agent.AgentActions;
import com.addf.backend.armature.agent.AgentTools.ComposedRow;
import com.addf.backend.armature.board.BoardChange;
import com.addf.backend.armature.board.BoardComposition;
import com.addf.backend.armature.board.BoardCompositionLinks;
import com.addf.backend.armature.board.BoardCompositionRepresentations;
import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.identity.ActingAs;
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
    private final BoardService boards;
    private final BoardCompositionLinks compositionLinks;
    private final BoardArtifacts boardArtifacts;
    private final A2aLinks links;
    private final JsonMapper json;

    ComposeBoardSkill(AgentActions actions, BoardService boards, BoardCompositionLinks compositionLinks,
            BoardArtifacts boardArtifacts, A2aLinks links, JsonMapper json) {
        this.actions = actions;
        this.boards = boards;
        this.compositionLinks = compositionLinks;
        this.boardArtifacts = boardArtifacts;
        this.links = links;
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
        BoardComposition result = composition;
        Map<String, Object> board = applied
                ? ActingAs.actor(actor, () -> boardArtifacts.board(actor, boards.board(actor, result.boardId())))
                : boardArtifacts.proposed(composition.proposal());
        String summary = applied
                ? "Applied: the board \"" + title + "\" " + (composition.newBoard() ? "was created" : "was reshaped")
                        + " with " + composition.changes().size() + " changes."
                : "Proposed " + composition.changes().size() + " changes to " + (composition.newBoard()
                        ? "a new board \"" + title + "\"" : "the board \"" + title + "\"")
                        + ". Nothing changes until the person applies it.";
        return new SkillResult(List.of(
                SkillResult.Output.data("board", board),
                SkillResult.Output.data("composition", composition(actor, composition)),
                SkillResult.Output.text("summary", summary)), summary);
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

    private Map<String, Object> composition(Actor actor, BoardComposition composition) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("@type", "BoardComposition");
        data.put("id", composition.id());
        data.put("href", links.absolute(BoardCompositionRepresentations.href(composition.id())));
        data.put("state", composition.state().name());
        data.put("newBoard", composition.newBoard());
        data.put("changes", composition.changes().stream().map(ComposeBoardSkill::change).toList());
        data.put("links", ActingAs.actor(actor, () -> links.hrefs(compositionLinks.composition(actor, composition))));
        return data;
    }

    private static Map<String, Object> change(BoardChange change) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("op", change.op());
        if (change.title() != null) {
            entry.put("title", change.title());
        }
        if (change.row() != null) {
            entry.put("row", change.row());
        }
        if (change.to() != null) {
            entry.put("to", change.to());
        }
        return entry;
    }
}
