package com.addf.backend.armature.identity.internal;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.addf.backend.armature.identity.Role;
import com.addf.backend.armature.identity.Scope;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/**
 * Where role assignments are kept. Two adapters, like users: in memory on the default profile and
 * PostgreSQL on the {@code postgres} profile (migration V3); both pass
 * {@code RoleAssignmentStoreContract}. Which permissions a role grants is not stored here: it is
 * {@link Role}, the one definition both adapters share.
 */
@SecondaryPort
@DesignPattern(pattern = Pattern.ADAPTER, role = "Target", doc = "docs/patterns/adapter.md")
@SolidPrinciple(value = Principle.LISKOV_SUBSTITUTION, note = "Every adapter passes RoleAssignmentStoreContract.")
public interface RoleAssignmentStore {

    /** Every assignment the user holds, at any scope. */
    List<RoleAssignment> assignmentsOf(String userId);

    /** The roles the user holds on one board, in one organization, or on the platform. */
    Set<Role> rolesOn(String userId, Scope scope, String scopeId);

    /** The assignment with this id, whoever holds it. */
    Optional<RoleAssignmentRecord> byId(String id);

    /** Everyone's assignments on one board, in one organization, or on the platform, oldest first. */
    List<RoleAssignmentRecord> onScope(Scope scope, String scopeId);

    /** Board scope assignments held by the members of one organization, oldest first. */
    List<RoleAssignmentRecord> onBoardsHeldInOrganization(String organizationId);

    /**
     * Adds the assignment, with a new id, and returns it; adding one that exists changes nothing and
     * returns the one kept.
     *
     * @throws IllegalArgumentException when the user does not exist
     */
    RoleAssignmentRecord assign(RoleAssignment assignment);

    /** Removes the assignment; removing one that does not exist changes nothing. */
    void revoke(RoleAssignment assignment);

    /** Removes every assignment on one board or organization, for example when the board is removed. */
    void revokeAllOn(Scope scope, String scopeId);
}
