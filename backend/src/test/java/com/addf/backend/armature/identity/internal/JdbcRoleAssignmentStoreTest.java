package com.addf.backend.armature.identity.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.addf.backend.armature.PostgresTest;
import com.addf.backend.armature.identity.Permission;
import com.addf.backend.armature.identity.Role;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The PostgreSQL adapter passes the same contract as the in memory one, and migration V3 seeds
 * exactly the permissions and roles that {@link Permission} and {@link Role} define (the catalog
 * test the spec calls {@code RoleCatalogTest}, kept here because it needs the same database).
 */
class JdbcRoleAssignmentStoreTest extends PostgresTest {

    @Autowired
    JdbcIdentityStore users;

    @Autowired
    JdbcRoleAssignmentStore assignments;

    @Autowired
    JdbcClient jdbc;

    @Nested
    class Contract extends RoleAssignmentStoreContract {

        @Override
        protected Stores newStores() {
            // Each test makes its own user, so the demo users' roles stay as other tests expect them.
            return new Stores(users, assignments);
        }
    }

    @Nested
    class Catalog {

        @Test
        void theMigrationSeedsEveryPermission() {
            Set<String> seeded = Set.copyOf(jdbc.sql("SELECT code FROM permission").query(String.class).list());
            assertThat(seeded).isEqualTo(java.util.Arrays.stream(Permission.values()).map(Permission::code)
                    .collect(Collectors.toSet()));
        }

        @Test
        void theMigrationSeedsEveryRoleWithItsScopeAndPermissions() {
            List<Map<String, Object>> roles = jdbc.sql("SELECT id, name, scope_type FROM role").query().listOfRows();
            assertThat(roles).hasSize(Role.values().length);
            for (Role role : Role.values()) {
                assertThat(roles).as(role.id()).contains(Map.of("id", role.id(), "name", role.displayName(),
                        "scope_type", role.scope().name()));
                Set<Permission> granted = jdbc.sql("SELECT permission_code FROM role_permission WHERE role_id = ?")
                        .param(role.id()).query(String.class).list().stream()
                        .map(Permission::fromCode).collect(Collectors.toSet());
                assertThat(granted).as(role.id()).isEqualTo(role.permissions());
            }
        }

        @Test
        void theDatabaseRefusesARoleAtTheWrongScope() {
            String bob = users.userByEmail("bob@example.com").orElseThrow().id();
            assertThatThrownBy(() -> jdbc.sql("""
                    INSERT INTO role_assignment (id, user_id, role_id, scope_type, scope_id)
                    VALUES ('wrong-scope', ?, 'board-viewer', 'ORGANIZATION', 'default')
                    """).param(bob).update())
                    .isInstanceOf(DataIntegrityViolationException.class);
        }
    
        /** Migration V4 gives the assignments that V3 left without an id one each (INC-01c3). */
        @Test
        void migrationV4GivesExistingAssignmentsAnId() {
            String schema = "v4_" + UUID.randomUUID().toString().replace("-", "");
            Flyway toV3 = Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                    .schemas(schema).target(MigrationVersion.fromVersion("3")).load();
            toV3.migrate();
            JdbcClient old = JdbcClient.create(new DriverManagerDataSource(
                    POSTGRES.getJdbcUrl() + "&currentSchema=" + schema, POSTGRES.getUsername(), POSTGRES.getPassword()));
            old.sql("INSERT INTO user_account (id, organization_id, email, display_name, password_hash, enabled) "
                    + "VALUES ('erin', 'default', 'erin@example.com', 'Erin', '{noop}x', true)").update();
            old.sql("INSERT INTO role_assignment (user_id, role_id, scope_type, scope_id) "
                    + "VALUES ('erin', 'support-agent', 'ORGANIZATION', 'default')").update();

            Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                    .schemas(schema).load().migrate();

            assertThat(old.sql("SELECT id FROM role_assignment WHERE user_id = 'erin'").query(String.class).single())
                    .isNotBlank();
        }
    }
}
