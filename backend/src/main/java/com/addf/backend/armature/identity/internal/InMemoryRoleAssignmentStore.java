package com.addf.backend.armature.identity.internal;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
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
    private final Set<RoleAssignment> assignments = new LinkedHashSet<>();

    public InMemoryRoleAssignmentStore(IdentityStore users) {
        this.users = users;
    }

    @Override
    public synchronized List<RoleAssignment> assignmentsOf(String userId) {
        return assignments.stream().filter(assignment -> assignment.userId().equals(userId)).toList();
    }

    @Override
    public synchronized Set<Role> rolesOn(String userId, Scope scope, String scopeId) {
        return assignments.stream()
                .filter(assignment -> assignment.userId().equals(userId) && assignment.scope() == scope
                        && assignment.scopeId().equals(scopeId))
                .map(RoleAssignment::role)
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public synchronized void assign(RoleAssignment assignment) {
        if (users.userById(assignment.userId()).isEmpty()) {
            throw new IllegalArgumentException("No user " + assignment.userId());
        }
        assignments.add(assignment);
    }

    @Override
    public synchronized void revoke(RoleAssignment assignment) {
        assignments.remove(assignment);
    }
}
