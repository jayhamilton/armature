package com.addf.backend.armature.a2a;

import java.util.List;
import java.util.Map;

import com.addf.backend.armature.board.Board;
import com.addf.backend.armature.board.BoardRow;
import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.board.GadgetInstance;
import com.addf.backend.armature.identity.ActingAs;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Permission;
import io.a2a.spec.AgentSkill;
import org.springframework.stereotype.Component;

/**
 * {@code summarize-board}: says what is on one of the person's boards, in words a peer can pass on (its title,
 * state, and each row's gadgets), with the board itself as JSON. It reads the board as the person, so a board they
 * may not read is not found.
 */
@Component
class SummarizeBoardSkill implements SkillHandler {

    static final String ID = "summarize-board";

    private final BoardService boards;
    private final BoardArtifacts boardArtifacts;

    SummarizeBoardSkill(BoardService boards, BoardArtifacts boardArtifacts) {
        this.boards = boards;
        this.boardArtifacts = boardArtifacts;
    }

    @Override
    public AgentSkill skill() {
        return new AgentSkill(ID, "Summarize a board",
                "Describes one of the person's boards: its title, state, and what each row's gadgets show, as text, "
                        + "with the board and its gadgets as JSON.",
                List.of("board", "summary"),
                List.of("What is on my Billing board?", "{\"skill\":\"summarize-board\",\"boardId\":\"<board id>\"}"),
                List.of("application/json"), List.of("text/plain", "application/json"), null);
    }

    @Override
    public List<Permission> scopes() {
        return List.of(Permission.BOARD_READ);
    }

    @Override
    public SkillResult handle(Actor actor, Map<String, Object> data) {
        String boardId = new SkillInput(ID, data).required("boardId");
        return ActingAs.actor(actor, () -> {
            Board board = boards.board(actor, boardId);
            String summary = summary(board);
            return new SkillResult(List.of(
                    SkillResult.Output.text("summary", summary),
                    SkillResult.Output.data("board", boardArtifacts.board(actor, board))),
                    "Summarized the board \"" + board.details().title() + "\".");
        });
    }

    static String summary(Board board) {
        StringBuilder text = new StringBuilder();
        text.append("The board \"").append(board.details().title()).append("\" is ")
                .append(board.state().name().toLowerCase()).append(".");
        if (board.details().description() != null && !board.details().description().isBlank()) {
            text.append(' ').append(board.details().description().strip());
            if (!board.details().description().strip().endsWith(".")) {
                text.append('.');
            }
        }
        if (board.rows().isEmpty()) {
            return text.append(" It has no rows yet.").toString();
        }
        int number = 1;
        for (BoardRow row : board.rows()) {
            text.append("\nRow ").append(number++).append(" (").append(row.layout().value()).append("): ");
            StringBuilder gadgets = new StringBuilder();
            for (int column = 0; column < row.layout().columnCount(); column++) {
                for (GadgetInstance gadget : board.column(row.id(), column)) {
                    if (!gadgets.isEmpty()) {
                        gadgets.append(", ");
                    }
                    gadgets.append('"').append(gadget.title()).append("\" (").append(gadget.type()).append(')');
                }
            }
            text.append(gadgets.isEmpty() ? "empty." : gadgets + ".");
        }
        return text.toString();
    }
}
