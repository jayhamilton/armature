package com.addf.backend.armature.channel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.addf.backend.armature.board.Board;
import com.addf.backend.armature.board.BoardRow;
import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.board.GadgetInstance;
import com.addf.backend.armature.datasource.GadgetDataService;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.problem.ProblemException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Builds a digest's notice as its owner (SPEC-INC-09, 09d): the board's title and state, then each gadget in the
 * board's order with its value now as one line ({@link ValueSummary}), read through the gadget's own data source. A
 * gadget that cannot be read says so in its line; the digest still goes. Call it as the owner ({@code ActingAs}).
 */
@Component
public class DigestBuilder {

    private final BoardService boards;
    private final GadgetDataService data;
    private final String linkBase;

    public DigestBuilder(BoardService boards, GadgetDataService data,
            @Value("${armature.channel.link-base:${armature.identity.issuer}}") String linkBase) {
        this.boards = boards;
        this.data = data;
        this.linkBase = linkBase.endsWith("/") ? linkBase.substring(0, linkBase.length() - 1) : linkBase;
    }

    /**
     * @throws ProblemException when the owner can no longer read the board
     */
    public Notice notice(Actor owner, Digest digest) {
        Board board = boards.board(owner, digest.boardId());
        String title = board.details().title();
        List<Notice.Item> items = new ArrayList<>();
        for (GadgetInstance gadget : inBoardOrder(board)) {
            items.add(new Notice.Item(gadget.title(), line(owner, gadget)));
        }
        return new Notice("digest", Notice.Urgency.NORMAL, title + ": your " + digest.schedule().adjective() + " digest",
                title + " is " + board.state().name() + ". Here is what each gadget shows now.", items,
                new Notice.Link(linkBase + "/board/" + board.id(), "Open " + title));
    }

    private String line(Actor owner, GadgetInstance gadget) {
        try {
            return ValueSummary.of(data.read(owner, gadget.id()).value());
        } catch (ProblemException unreadable) {
            return "could not be read: " + unreadable.type().title().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Row by row, then column, then order within the column: how the board reads. */
    private static List<GadgetInstance> inBoardOrder(Board board) {
        List<String> rows = board.rows().stream().map(BoardRow::id).toList();
        return board.gadgets().stream().sorted(Comparator.comparingInt((GadgetInstance gadget) -> rows.indexOf(gadget.rowId()))
                .thenComparingInt(GadgetInstance::column).thenComparingInt(GadgetInstance::order)).toList();
    }
}
