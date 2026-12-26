package com.addf.backend.armature.identity;

import java.util.Set;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Who is calling: a person, in the one organization that is their tenant, with the roles they hold
 * there and on the platform. Every board belongs to an organization, and an actor only ever reaches
 * its own organization's boards (Platform Admin aside, see {@link AccessPolicy}).
 *
 * <p>Board scope roles are not here: one person can be shared thousands of boards, and a check only
 * needs the roles for the board in question, so {@link AccessPolicy} looks those up itself
 * (SPEC-INC-01c2, decision 4).
 *
 * <p>When another organization's agent acts for the person (an A2A peer, SPEC-INC-08), {@link #peer()} names it,
 * and every permission must be granted to the peer as well as held by the person.
 *
 * @param roles organization scope roles (in {@code organizationId}) and platform scope roles
 * @param peer the agent acting for the person, or null when the person acts themselves
 */
@ValueObject
public record Actor(String userId, String organizationId, String displayName, Set<Role> roles, PeerAgent peer) {

    public Actor {
        roles = Set.copyOf(roles);
        if (roles.stream().anyMatch(role -> role.scope() == Scope.BOARD)) {
            throw new IllegalArgumentException("Board scope roles are looked up per board, not carried on the actor");
        }
    }

    /** The person acting themselves. */
    public Actor(String userId, String organizationId, String displayName, Set<Role> roles) {
        this(userId, organizationId, displayName, roles, null);
    }

    /** An actor with no organization or platform role: a plain member of the organization. */
    public Actor(String userId, String organizationId, String displayName) {
        this(userId, organizationId, displayName, Set.of());
    }

    /** The same person, with {@code peer} acting for them. */
    public Actor actingThrough(PeerAgent peer) {
        return new Actor(userId, organizationId, displayName, roles, peer);
    }
}
