package com.addf.backend.armature.board;

import java.time.Instant;
import java.util.List;

import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;

/**
 * A proposed new shape for a board, the task resource an assistant's {@code compose_board} makes
 * (SPEC-INC-03, 03a): the proposal, its diff against the board it was made from, and where it stands
 * in its lifecycle. Immutable; every transition returns a new composition with {@code version} one
 * higher, exposed as its {@code ETag}.
 *
 * @param authorId the user who proposed it; nobody else can see it (decision 6)
 * @param boardId the board it changes, or the id the new board will have
 * @param newBoard whether applying it creates the board
 * @param baseVersion the board's version the proposal was made from ({@code 0} for a new board)
 * @param proposal the whole board proposed, every row and gadget with its id
 * @param changes the diff, computed when proposed
 * @param previous the board as it was just before the apply, which undo puts back ({@code null} until applied)
 * @param appliedVersion the board's version the apply made ({@code 0} until applied)
 */
@AggregateRoot
public record BoardComposition(@Identity String id, String organizationId, String authorId, String boardId,
        boolean newBoard, long baseVersion, BoardProposal proposal, List<BoardChange> changes,
        CompositionState state, long version, Instant creationDate, Instant lastUpdate, BoardProposal previous,
        long appliedVersion) {

    public BoardComposition {
        changes = List.copyOf(changes);
    }

    static BoardComposition propose(String id, String organizationId, String authorId, String boardId,
            Board base, BoardProposal proposal, CompositionState initial, Instant now) {
        return new BoardComposition(id, organizationId, authorId, boardId, base == null,
                base == null ? 0 : base.version(), proposal, BoardDiff.between(base, proposal), initial, 1, now, now,
                null, 0);
    }

    /** The composition after a transition; an apply also records what undo needs. */
    BoardComposition transitioned(CompositionState next, Instant now, BoardProposal previousBoard, long applied) {
        return new BoardComposition(id, organizationId, authorId, boardId, newBoard, baseVersion, proposal, changes,
                next, version + 1, creationDate, now, previousBoard, applied);
    }

    BoardComposition transitioned(CompositionState next, Instant now) {
        return transitioned(next, now, previous, appliedVersion);
    }
}
