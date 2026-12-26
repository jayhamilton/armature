package com.addf.backend.armature.identity;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.Test;

import com.addf.backend.armature.identity.internal.InMemoryIdentityStore;
import com.addf.backend.armature.identity.internal.InMemoryRoleAssignmentStore;
import com.addf.backend.armature.identity.internal.RoleAssignment;
import com.addf.backend.armature.identity.internal.UserAccount;

/** Each rule of {@link AccessPolicy}, one at a time. {@link AuthorizationMatrixTest} covers every combination. */
class AccessPolicyTest {

    private final InMemoryIdentityStore users = new InMemoryIdentityStore();
    private final InMemoryRoleAssignmentStore assignments = new InMemoryRoleAssignmentStore(users);
    private final AccessPolicy policy = new AccessPolicy(assignments);

    private final ProtectedResource alicesBoard = new ProtectedResource("Board", "b1", "default", "alice", "DRAFT");

    AccessPolicyTest() {
        users.save(new UserAccount("bob", "default", "bob@example.com", "Bob", "{noop}x", true));
    }

    @Test
    void theOwnerHoldsEveryOwnerPermissionButNoOrganizationPermission() {
        Actor alice = new Actor("alice", "default", "Alice");
        assertThat(Permission.values()).allSatisfy(permission -> assertThat(policy.permits(alice, permission, alicesBoard))
                .as(permission.code()).isEqualTo(Role.OWNER.grants(permission)));
    }

    @Test
    void aPeerActingForThePersonMayDoOnlyWhatBothThePersonAndItsGrantAllow() {
        Actor alice = new Actor("alice", "default", "Alice")
                .actingThrough(new PeerAgent("billing-agent", Set.of(Permission.BOARD_READ, Permission.ORG_MANAGE)));
        assertThat(policy.permits(alice, Permission.BOARD_READ, alicesBoard)).isTrue();
        // Alice owns the board, but the peer was not granted board:edit.
        assertThat(policy.permits(alice, Permission.BOARD_EDIT, alicesBoard)).isFalse();
        // The peer was granted org:manage, but Alice does not hold it here.
        assertThat(policy.permits(alice, Permission.ORG_MANAGE, alicesBoard)).isFalse();
        assertThat(policy.peerGrants(alice, Permission.BOARD_READ)).isTrue();
        assertThat(policy.peerGrants(alice, Permission.AGENT_COMPOSE)).isFalse();
        assertThat(policy.peerGrants(new Actor("alice", "default", "Alice"), Permission.AGENT_COMPOSE)).isTrue();
    }

    @Test
    void aPeersScopesAreReadAsPermissionsAndOtherScopesGrantNothing() {
        PeerAgent peer = PeerAgent.fromScopes("billing-agent", java.util.List.of("board:read", "openid", "agent:compose"));
        assertThat(peer.granted()).containsExactlyInAnyOrder(Permission.BOARD_READ, Permission.AGENT_COMPOSE);
    }

    @Test
    void aMemberWithNoRoleHoldsNothing() {
        Actor bob = new Actor("bob", "default", "Bob");
        assertThat(policy.permits(bob, Permission.BOARD_READ, alicesBoard)).isFalse();
    }

    @Test
    void aBoardRoleCountsOnThatBoardOnly() {
        assignments.assign(new RoleAssignment("bob", Role.VIEWER, "b1"));
        Actor bob = new Actor("bob", "default", "Bob");
        assertThat(policy.permits(bob, Permission.BOARD_READ, alicesBoard)).isTrue();
        assertThat(policy.permits(bob, Permission.BOARD_EDIT, alicesBoard)).isFalse();
        ProtectedResource another = new ProtectedResource("Board", "b2", "default", "alice", "DRAFT");
        assertThat(policy.permits(bob, Permission.BOARD_READ, another)).isFalse();
    }

    @Test
    void anOrganizationRoleCountsOnEveryBoardOfThatOrganization() {
        Actor dave = new Actor("dave", "default", "Dave", Set.of(Role.SUPPORT_AGENT));
        assertThat(policy.permits(dave, Permission.BOARD_READ, alicesBoard)).isTrue();
        assertThat(policy.permits(dave, Permission.BOARD_EDIT, alicesBoard)).isFalse();
    }

    @Test
    void noRoleReachesAnotherOrganizationExceptPlatformAdmin() {
        Actor carol = new Actor("carol", "globex", "Carol", Set.of(Role.ORG_ADMIN));
        assertThat(policy.permits(carol, Permission.BOARD_READ, alicesBoard)).isFalse();
        // A board role somehow held across organizations does not count either.
        users.save(new UserAccount("carol", "default", "carol@example.com", "Carol", "{noop}x", true));
        assignments.assign(new RoleAssignment("carol", Role.OWNER, "b1"));
        assertThat(policy.permits(carol, Permission.BOARD_READ, alicesBoard)).isFalse();

        Actor root = new Actor("root", "globex", "Root", Set.of(Role.PLATFORM_ADMIN));
        assertThat(policy.permits(root, Permission.BOARD_EDIT, alicesBoard)).isTrue();
    }

    @Test
    void aBoardWithNoOwnerIsReachedOnlyThroughRoles() {
        ProtectedResource ownerless = new ProtectedResource("Board", "b3", "default", null, "DRAFT");
        assertThat(policy.permits(new Actor("alice", "default", "Alice"), Permission.BOARD_READ, ownerless)).isFalse();
        assertThat(policy.permits(new Actor("alice", "default", "Alice", Set.of(Role.ORG_ADMIN)), Permission.BOARD_READ,
                ownerless)).isTrue();
    }
}
