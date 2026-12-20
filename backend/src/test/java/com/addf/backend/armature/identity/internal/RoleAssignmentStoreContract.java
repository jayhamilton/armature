package com.addf.backend.armature.identity.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.addf.backend.armature.identity.Role;
import com.addf.backend.armature.identity.Scope;

/**
 * What every {@link RoleAssignmentStore} adapter must do. Each adapter's test supplies a fresh pair
 * of stores (users and assignments) whose users store has the Default organization.
 */
public abstract class RoleAssignmentStoreContract {

    protected record Stores(IdentityStore users, RoleAssignmentStore assignments) {
    }

    private IdentityStore users;
    private RoleAssignmentStore assignments;
    private String erin;

    protected abstract Stores newStores();

    @BeforeEach
    void freshStores() {
        Stores stores = newStores();
        users = stores.users();
        assignments = stores.assignments();
        erin = UUID.randomUUID().toString();
        users.save(new UserAccount(erin, "default", "erin-" + erin + "@example.com", "Erin", "{noop}x", true));
    }

    @Test
    void aUserStartsWithNoRoles() {
        assertThat(assignments.assignmentsOf(erin)).isEmpty();
        assertThat(assignments.rolesOn(erin, Scope.ORGANIZATION, "default")).isEmpty();
    }

    @Test
    void assignmentsAreFoundByUserAndByScope() {
        String board = UUID.randomUUID().toString();
        assignments.assign(new RoleAssignment(erin, Role.SUPPORT_AGENT, "default"));
        assignments.assign(new RoleAssignment(erin, Role.EDITOR, board));
        assignments.assign(RoleAssignment.onPlatform(erin, Role.CAPABILITY_ADMIN));

        assertThat(assignments.assignmentsOf(erin)).containsExactlyInAnyOrder(
                new RoleAssignment(erin, Role.SUPPORT_AGENT, "default"),
                new RoleAssignment(erin, Role.EDITOR, board),
                RoleAssignment.onPlatform(erin, Role.CAPABILITY_ADMIN));
        assertThat(assignments.rolesOn(erin, Scope.BOARD, board)).containsExactly(Role.EDITOR);
        assertThat(assignments.rolesOn(erin, Scope.BOARD, "another-board")).isEmpty();
        assertThat(assignments.rolesOn(erin, Scope.ORGANIZATION, "default")).containsExactly(Role.SUPPORT_AGENT);
        assertThat(assignments.rolesOn(erin, Scope.PLATFORM, Scope.PLATFORM_ID)).containsExactly(Role.CAPABILITY_ADMIN);
    }

    @Test
    void assigningTwiceKeepsOneAssignment() {
        String board = UUID.randomUUID().toString();
        assignments.assign(new RoleAssignment(erin, Role.VIEWER, board));
        assignments.assign(new RoleAssignment(erin, Role.VIEWER, board));
        assertThat(assignments.assignmentsOf(erin)).hasSize(1);
    }

    @Test
    void revokingRemovesOnlyThatAssignment() {
        String board = UUID.randomUUID().toString();
        assignments.assign(new RoleAssignment(erin, Role.VIEWER, board));
        assignments.assign(new RoleAssignment(erin, Role.EDITOR, board));
        assignments.revoke(new RoleAssignment(erin, Role.VIEWER, board));
        assignments.revoke(new RoleAssignment(erin, Role.OWNER, board));
        assertThat(assignments.rolesOn(erin, Scope.BOARD, board)).containsExactly(Role.EDITOR);
    }

    @Test
    void anAssignmentNeedsAUserThatExists() {
        assertThatThrownBy(() -> assignments.assign(new RoleAssignment("nobody", Role.VIEWER, "a-board")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anAssignmentGetsAnIdAndIsFoundByIt() {
        String board = UUID.randomUUID().toString();
        RoleAssignmentRecord stored = assignments.assign(new RoleAssignment(erin, Role.VIEWER, board));

        assertThat(stored.id()).isNotBlank();
        assertThat(stored.assignment()).isEqualTo(new RoleAssignment(erin, Role.VIEWER, board));
        assertThat(stored.created()).isNotNull();
        assertThat(assignments.byId(stored.id())).contains(stored);
        assertThat(assignments.byId("no-such-assignment")).isEmpty();
    }

    @Test
    void assigningTwiceReturnsTheAssignmentKept() {
        String board = UUID.randomUUID().toString();
        RoleAssignmentRecord first = assignments.assign(new RoleAssignment(erin, Role.VIEWER, board));
        assertThat(assignments.assign(new RoleAssignment(erin, Role.VIEWER, board))).isEqualTo(first);
    }

    @Test
    void assignmentsAreListedByScope() {
        String board = UUID.randomUUID().toString();
        String frank = UUID.randomUUID().toString();
        users.save(new UserAccount(frank, "default", "frank-" + frank + "@example.com", "Frank", "{noop}x", true));
        RoleAssignmentRecord erinViews = assignments.assign(new RoleAssignment(erin, Role.VIEWER, board));
        RoleAssignmentRecord frankEdits = assignments.assign(new RoleAssignment(frank, Role.EDITOR, board));
        assignments.assign(new RoleAssignment(erin, Role.VIEWER, "another-board"));

        assertThat(assignments.onScope(Scope.BOARD, board)).containsExactly(erinViews, frankEdits);
        assertThat(assignments.onBoardsHeldInOrganization("default")).contains(erinViews, frankEdits)
                .allMatch(stored -> stored.assignment().scope() == Scope.BOARD);
        assertThat(assignments.onBoardsHeldInOrganization("no-such-organization")).isEmpty();
    }

    @Test
    void revokingAllOnAScopeLeavesOtherScopesAlone() {
        String board = UUID.randomUUID().toString();
        assignments.assign(new RoleAssignment(erin, Role.VIEWER, board));
        assignments.assign(new RoleAssignment(erin, Role.EDITOR, "another-" + board));
        assignments.assign(new RoleAssignment(erin, Role.SUPPORT_AGENT, "default"));

        assignments.revokeAllOn(Scope.BOARD, board);

        assertThat(assignments.onScope(Scope.BOARD, board)).isEmpty();
        assertThat(assignments.assignmentsOf(erin)).containsExactlyInAnyOrder(
                new RoleAssignment(erin, Role.EDITOR, "another-" + board),
                new RoleAssignment(erin, Role.SUPPORT_AGENT, "default"));
    }
}
