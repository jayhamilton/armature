package com.addf.backend.armature.identity.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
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
    public Optional<RoleAssignmentRecord> byId(String id) {
        return jdbc.sql(SELECT + " WHERE id = ?").param(id).query(JdbcRoleAssignmentStore::record).optional();
    }

    @Override
    public List<RoleAssignmentRecord> onScope(Scope scope, String scopeId) {
        return jdbc.sql(SELECT + " WHERE scope_type = ? AND scope_id = ? ORDER BY created, id")
                .params(scope.name(), scopeId).query(JdbcRoleAssignmentStore::record).list();
    }

    @Override
    public List<RoleAssignmentRecord> onBoardsHeldInOrganization(String organizationId) {
        return jdbc.sql(SELECT + " WHERE scope_type = 'BOARD'"
                + " AND user_id IN (SELECT id FROM user_account WHERE organization_id = ?) ORDER BY created, id")
                .param(organizationId).query(JdbcRoleAssignmentStore::record).list();
    }

    @Override
    public RoleAssignmentRecord assign(RoleAssignment assignment) {
        try {
            jdbc.sql("""
                    INSERT INTO role_assignment (id, user_id, role_id, scope_type, scope_id, created)
                    VALUES (?, ?, ?, ?, ?, ?)
                    ON CONFLICT (user_id, role_id, scope_type, scope_id) DO NOTHING
                    """)
                    .params(UUID.randomUUID().toString(), assignment.userId(), assignment.role().id(),
                            assignment.scope().name(), assignment.scopeId(),
                            Timestamp.from(Instant.now().truncatedTo(ChronoUnit.MICROS)))
                    .update();
        } catch (DataIntegrityViolationException refused) {
            throw new IllegalArgumentException("Cannot assign " + assignment + ": "
                    + refused.getMostSpecificCause().getMessage(), refused);
        }
        return jdbc.sql(SELECT + " WHERE user_id = ? AND role_id = ? AND scope_type = ? AND scope_id = ?")
                .params(assignment.userId(), assignment.role().id(), assignment.scope().name(), assignment.scopeId())
                .query(JdbcRoleAssignmentStore::record).single();
    }

    @Override
    public void revoke(RoleAssignment assignment) {
        jdbc.sql("DELETE FROM role_assignment WHERE user_id = ? AND role_id = ? AND scope_type = ? AND scope_id = ?")
                .params(assignment.userId(), assignment.role().id(), assignment.scope().name(), assignment.scopeId())
                .update();
    }

    @Override
    public void revokeAllOn(Scope scope, String scopeId) {
        jdbc.sql("DELETE FROM role_assignment WHERE scope_type = ? AND scope_id = ?").params(scope.name(), scopeId)
                .update();
    }

    private static final String SELECT = "SELECT id, user_id, role_id, scope_id, created FROM role_assignment";

    private static RoleAssignmentRecord record(ResultSet row, int number) throws SQLException {
        return new RoleAssignmentRecord(row.getString("id"), new RoleAssignment(row.getString("user_id"),
                Role.fromId(row.getString("role_id")), row.getString("scope_id")),
                row.getTimestamp("created").toInstant());
    }
}
