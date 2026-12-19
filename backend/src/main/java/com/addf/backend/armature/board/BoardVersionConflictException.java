package com.addf.backend.armature.board;

import java.util.List;
import java.util.Map;

import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;

/**
 * A change was made against a copy of the board that is no longer current: the
 * {@code board-version-conflict} problem (status 412). Raised when the client's {@code If-Match}
 * names an older version, and when two changes race to save the same version.
 *
 * <p>The problem links {@code current}, the board as it is now, so the client can reload it,
 * reapply its change, and send the new {@code ETag}.
 */
public class BoardVersionConflictException extends ProblemException {

    public BoardVersionConflictException(String boardId, long currentVersion) {
        super(ProblemType.BOARD_VERSION_CONFLICT, "Board '" + boardId + "' is at version " + currentVersion
                + ", so this change, made against an older copy, was not applied. Read the board again, "
                + "reapply the change, and send its new ETag in If-Match.",
                List.of(), Map.of("current", BoardRepresentations.boardHref(boardId)));
    }
}
