package com.addf.backend.armature.identity.internal.web;

import java.util.List;
import java.util.Map;

import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;

/**
 * A person already holds a role on this board: the {@code already-shared} problem (status 409). A
 * person holds at most one role on a board (SPEC-INC-01c3, decision 4), so a second share, at any
 * role, is refused. The problem links {@code current}, the assignment that exists, so the client can
 * remove it before sharing again at another role.
 */
public class AlreadySharedException extends ProblemException {

    public AlreadySharedException(String userName, String roleName, String assignmentId) {
        super(ProblemType.ALREADY_SHARED, "This board is already shared with " + userName + " as " + roleName
                + ". A person holds one role on a board: to change it, remove the current assignment and share again.",
                List.of(), Map.of("current", IdentityRepresentations.assignmentHref(assignmentId)));
    }
}
