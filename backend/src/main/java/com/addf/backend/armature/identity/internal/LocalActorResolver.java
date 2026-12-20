package com.addf.backend.armature.identity.internal;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.Role;
import com.addf.backend.armature.identity.Scope;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;

/**
 * Resolves actors issued by Armature's own authorization server: the subject is a user id, and the
 * user's organization and roles come from the stores, not from the token, so a user moved to another
 * organization, or given or refused a role, is changed at once.
 */
@SecondaryAdapter
@Component
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
class LocalActorResolver implements ActorResolver {

    private final IdentityStore store;
    private final RoleAssignmentStore assignments;

    LocalActorResolver(IdentityStore store, RoleAssignmentStore assignments) {
        this.store = store;
        this.assignments = assignments;
    }

    @Override
    public Optional<Actor> resolve(String subject, Map<String, Object> claims) {
        return store.userById(subject)
                .filter(UserAccount::enabled)
                .map(user -> new Actor(user.id(), user.organizationId(), user.displayName(), rolesOf(user)));
    }

    /** Organization roles in the user's own organization, and platform roles; board roles are looked up per board. */
    private Set<Role> rolesOf(UserAccount user) {
        return assignments.assignmentsOf(user.id()).stream()
                .filter(assignment -> assignment.scope() == Scope.PLATFORM
                        || assignment.scope() == Scope.ORGANIZATION && assignment.scopeId().equals(user.organizationId()))
                .map(RoleAssignment::role)
                .collect(Collectors.toUnmodifiableSet());
    }
}
