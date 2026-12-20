package com.addf.backend.armature.identity.internal;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.addf.backend.armature.identity.Role;
import com.addf.backend.armature.identity.Scope;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;

/**
 * Role assignments in PostgreSQL (migration V3), on the {@code postgres} profile. Plain SQL through
 * {@link JdbcClient}, like {@link JdbcIdentityStore}. The table's foreign key on
 * {@code (role_id, scope_type)} lets the database refuse a role at the wrong scope.
 */
@SecondaryAdapter
@Repository
@Profile("postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class JdbcRoleAssignmentStore implements RoleAssignmentStore {

    private final JdbcClient jdbc;

    JdbcRoleAssignmentStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<RoleAssignment> assignmentsOf(String userId) {
        return jdbc.sql("SELECT role_id, scope_id FROM role_assignment WHERE user_id = ? ORDER BY role_id, scope_id")
                .param(userId)
                .query((row, number) -> new RoleAssignment(userId, Role.fromId(row.getString("role_id")),
                        row.getString("scope_id")))
                .list();
    }

    @Override
    public Set<Role> rolesOn(String userId, Scope scope, String scopeId) {
        return jdbc.sql("SELECT role_id FROM role_assignment WHERE user_id = ? AND scope_type = ? AND scope_id = ?")
                .params(userId, scope.name(), scopeId)
                .query(String.class).list().stream()
                .map(Role::fromId)
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public void assign(RoleAssignment assignment) {
        try {
            jdbc.sql("""
                    INSERT INTO role_assignment (user_id, role_id, scope_type, scope_id) VALUES (?, ?, ?, ?)
                    ON CONFLICT DO NOTHING
                    """)
                    .params(assignment.userId(), assignment.role().id(), assignment.scope().name(), assignment.scopeId())
                    .update();
        } catch (DataIntegrityViolationException refused) {
            throw new IllegalArgumentException("Cannot assign " + assignment + ": "
                    + refused.getMostSpecificCause().getMessage(), refused);
        }
    }

    @Override
    public void revoke(RoleAssignment assignment) {
        jdbc.sql("DELETE FROM role_assignment WHERE user_id = ? AND role_id = ? AND scope_type = ? AND scope_id = ?")
                .params(assignment.userId(), assignment.role().id(), assignment.scope().name(), assignment.scopeId())
                .update();
    }
}
