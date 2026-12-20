package com.addf.backend.armature.identity.internal.web;

import java.util.List;
import java.util.Optional;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import com.addf.backend.armature.identity.AccessPolicy;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Permission;
import com.addf.backend.armature.identity.ProtectedResource;
import com.addf.backend.armature.identity.Role;
import com.addf.backend.armature.identity.Scope;
import com.addf.backend.armature.identity.ScopedResources;
import com.addf.backend.armature.identity.internal.IdentityStore;
import com.addf.backend.armature.identity.internal.RoleAssignment;
import com.addf.backend.armature.identity.internal.RoleAssignmentRecord;
import com.addf.backend.armature.identity.internal.RoleAssignmentStore;
import com.addf.backend.armature.identity.internal.UserAccount;
import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import com.addf.backend.armature.problem.NotPermittedException;
import com.addf.backend.armature.problem.ResourceNotFoundException;

/**
 * Sharing a board: a role assignment at board scope (plan, "Authorization"). The only writer of
 * board scope assignments. Who may share is decided by {@link AccessPolicy}, through the same
 * method security as the board resources, so a refusal here reads exactly like one there.
 *
 * <p>Rules (SPEC-INC-01c3): sharing needs {@code board:share}; only an enabled member of the board's
 * organization can be given a role; the board's owner holds Owner already; a person holds at most
 * one role on a board. Anyone who may read a board sees who it is shared with; removing a share
 * needs {@code board:share}, except that a person may always remove their own.
 */
@Service
public class SharingService {

    /** The {@code @type} sharing applies to: only boards, until administration (decision 5). */
    static final String BOARD = "Board";

    /** An assignment with what it takes to show it: the person it names and the board's {@code href}. */
    public record Share(RoleAssignmentRecord stored, UserAccount holder, String boardHref) {
    }

    private final RoleAssignmentStore assignments;
    private final IdentityStore users;
    private final AccessPolicy policy;
    private final ScopedResources boards;

    public SharingService(RoleAssignmentStore assignments, IdentityStore users, AccessPolicy policy,
            List<ScopedResources> resources) {
        this.assignments = assignments;
        this.users = users;
        this.policy = policy;
        this.boards = resources.stream().filter(scoped -> scoped.type().equals(BOARD)).findFirst()
                .orElseThrow(() -> new IllegalStateException("No ScopedResources for @type 'Board'"));
    }

    /**
     * Gives the person a role on the board.
     *
     * @throws InvalidRequestException when the person is not an enabled member of the board's
     *         organization, or owns the board
     * @throws AlreadySharedException when the person already holds a role on the board
     */
    @PreAuthorize("hasPermission(#boardId, 'Board', 'board:share')")
    public Share share(Actor actor, String boardId, String userId, Role role) {
        ProtectedResource board = boards.find(boardId).orElseThrow(() -> new ResourceNotFoundException("board", boardId));
        UserAccount holder = users.userById(userId == null ? "" : userId)
                .filter(user -> user.enabled() && user.organizationId().equals(board.organizationId()))
                .orElseThrow(() -> invalid("/user/id", "There is no member of this board's organization with id '"
                        + userId + "'. Find people with GET /user."));
        if (board.ownedBy(userId)) {
            throw invalid("/user/id", holder.displayName() + " owns this board, so they already hold Owner on it.");
        }
        Optional<RoleAssignmentRecord> existing = assignments.onScope(Scope.BOARD, boardId).stream()
                .filter(stored -> stored.assignment().userId().equals(userId)).findFirst();
        if (existing.isPresent()) {
            throw new AlreadySharedException(holder.displayName(), existing.get().assignment().role().displayName(),
                    existing.get().id());
        }
        return share(assignments.assign(new RoleAssignment(userId, role, boardId)), holder);
    }

    /** Board scope assignments on the boards the actor may read, oldest first. */
    public List<Share> visibleTo(Actor actor) {
        return assignments.onBoardsHeldInOrganization(actor.organizationId()).stream()
                .filter(stored -> readable(actor, stored).isPresent())
                .map(this::share)
                .toList();
    }

    /** One assignment, if it is on a board the actor may read; otherwise it is not found. */
    public Share one(Actor actor, String id) {
        return share(visible(actor, id));
    }

    /** Removes the assignment: with {@code board:share} on its board, or when it names the actor. */
    public void unshare(Actor actor, String id) {
        RoleAssignmentRecord stored = visible(actor, id);
        String boardId = stored.assignment().scopeId();
        boolean ownShare = stored.assignment().userId().equals(actor.userId());
        if (!ownShare && !readable(actor, stored).map(board -> policy.permits(actor, Permission.BOARD_SHARE, board))
                .orElse(false)) {
            throw NotPermittedException.missing(Permission.BOARD_SHARE.code(), "board", boardId);
        }
        assignments.revoke(stored.assignment());
    }

    private RoleAssignmentRecord visible(Actor actor, String id) {
        return assignments.byId(id).filter(stored -> readable(actor, stored).isPresent())
                .orElseThrow(() -> new ResourceNotFoundException("role assignment", id));
    }

    /** The board the assignment is on, if it is a board the actor may read. */
    private Optional<ProtectedResource> readable(Actor actor, RoleAssignmentRecord stored) {
        if (stored.assignment().scope() != Scope.BOARD) {
            return Optional.empty();
        }
        return boards.find(stored.assignment().scopeId())
                .filter(board -> policy.permits(actor, Permission.BOARD_READ, board));
    }

    private Share share(RoleAssignmentRecord stored) {
        return share(stored, users.userById(stored.assignment().userId()).orElseThrow());
    }

    private Share share(RoleAssignmentRecord stored, UserAccount holder) {
        return new Share(stored, holder, boards.href(stored.assignment().scopeId()));
    }

    private static InvalidRequestException invalid(String pointer, String detail) {
        return new InvalidRequestException(List.of(new FieldProblem(pointer, detail)));
    }
}
