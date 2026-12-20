package com.addf.backend.armature.identity.internal;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import com.addf.backend.armature.identity.Role;
import com.addf.backend.armature.identity.Scope;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;

/** Role assignments in memory: the zero setup default, gone when the process stops. */
@SecondaryAdapter
@Repository
@Profile("!postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class InMemoryRoleAssignmentStore implements RoleAssignmentStore {

    private final IdentityStore users;
    /** By what is assigned, in the order assigned, so assigning twice keeps the first. */
    private final Map<RoleAssignment, RoleAssignmentRecord> assignments = new LinkedHashMap<>();

    public InMemoryRoleAssignmentStore(IdentityStore users) {
        this.users = users;
    }

    @Override
    public synchronized List<RoleAssignment> assignmentsOf(String userId) {
        return assignments.keySet().stream().filter(assignment -> assignment.userId().equals(userId)).toList();
    }

    @Override
    public synchronized Set<Role> rolesOn(String userId, Scope scope, String scopeId) {
        return assignments.keySet().stream()
                .filter(assignment -> assignment.userId().equals(userId) && on(assignment, scope, scopeId))
                .map(RoleAssignment::role)
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public synchronized Optional<RoleAssignmentRecord> byId(String id) {
        return assignments.values().stream().filter(stored -> stored.id().equals(id)).findFirst();
    }

    @Override
    public synchronized List<RoleAssignmentRecord> onScope(Scope scope, String scopeId) {
        return assignments.values().stream().filter(stored -> on(stored.assignment(), scope, scopeId)).toList();
    }

    @Override
    public synchronized List<RoleAssignmentRecord> onBoardsHeldInOrganization(String organizationId) {
        return assignments.values().stream()
                .filter(stored -> stored.assignment().scope() == Scope.BOARD)
                .filter(stored -> users.userById(stored.assignment().userId())
                        .map(user -> user.organizationId().equals(organizationId)).orElse(false))
                .toList();
    }

    @Override
    public synchronized RoleAssignmentRecord assign(RoleAssignment assignment) {
        if (users.userById(assignment.userId()).isEmpty()) {
            throw new IllegalArgumentException("No user " + assignment.userId());
        }
        return assignments.computeIfAbsent(assignment, what -> new RoleAssignmentRecord(UUID.randomUUID().toString(),
                what, Instant.now().truncatedTo(ChronoUnit.MICROS)));
    }

    @Override
    public synchronized void revoke(RoleAssignment assignment) {
        assignments.remove(assignment);
    }

    @Override
    public synchronized void revokeAllOn(Scope scope, String scopeId) {
        assignments.keySet().removeIf(assignment -> on(assignment, scope, scopeId));
    }

    private static boolean on(RoleAssignment assignment, Scope scope, String scopeId) {
        return assignment.scope() == scope && assignment.scopeId().equals(scopeId);
    }
}
