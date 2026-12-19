package com.addf.backend.armature.board;

import java.util.function.LongPredicate;

import com.addf.backend.armature.tmf.IfMatch;

/**
 * Which versions of a board a change may be applied to: the client's {@code If-Match} in the
 * board's own terms. {@link BoardService} checks it against the board it loads, and the
 * {@link BoardRepository} then refuses to save over anything newer, so a change is applied to the
 * version the client saw or not at all.
 */
public final class ExpectedVersion {

    private static final ExpectedVersion ANY = new ExpectedVersion(version -> true);

    private final LongPredicate accepts;

    private ExpectedVersion(LongPredicate accepts) {
        this.accepts = accepts;
    }

    /** Whatever version is stored now (no {@code If-Match}, or {@code If-Match: *}). */
    public static ExpectedVersion any() {
        return ANY;
    }

    /** Exactly this version. */
    public static ExpectedVersion of(long version) {
        return new ExpectedVersion(candidate -> candidate == version);
    }

    /** The versions whose entity tag the header names. */
    public static ExpectedVersion from(IfMatch ifMatch) {
        if (ifMatch.isAbsent() || ifMatch.isAny()) {
            return ANY;
        }
        return new ExpectedVersion(version -> ifMatch.matches(IfMatch.etag(version)));
    }

    /** @throws BoardVersionConflictException when the board is not at an expected version */
    public void check(Board board) {
        if (!accepts.test(board.version())) {
            throw new BoardVersionConflictException(board.id(), board.version());
        }
    }
}
