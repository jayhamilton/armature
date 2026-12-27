package com.addf.backend.armature.identity.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import javax.sql.DataSource;

import com.addf.backend.armature.PostgresTest;
import com.addf.backend.armature.identity.ActingAs;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Row level security (SPEC-INC-10, 10b): with plain SQL, as the application's own role, a connection set for one
 * organization reads and writes only that organization's rows, and {@link TenantDataSource} sets each connection from
 * whoever the work on the thread is for.
 */
class RowLevelSecurityTest extends PostgresTest {

    @Autowired
    DataSource dataSource;

    @Autowired
    IdentityStore identities;

    @Autowired
    ActorResolver actors;

    @Test
    void theApplicationRoleIsBoundByThePolicies() throws SQLException {
        assertThat(dataSource).isInstanceOf(TenantDataSource.class);
        try (Connection connection = dataSource.getConnection()) {
            assertThat(text(connection, "SELECT current_user")).isEqualTo(APPLICATION_ROLE);
            assertThat(text(connection, "SELECT (rolsuper OR rolbypassrls)::text FROM pg_roles WHERE rolname = current_user"))
                    .isEqualTo("false");
        }
    }

    @Test
    void aConnectionSetForOneOrganizationSeesAndWritesOnlyItsRows() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            set(connection, "*");
            assertThat(count(connection, "SELECT count(*) FROM board WHERE organization_id = 'default'"))
                    .as("the demo's Customer services board").isPositive();

            set(connection, "globex");
            assertThat(count(connection, "SELECT count(*) FROM board WHERE organization_id = 'default'")).isZero();
            assertThat(count(connection, "SELECT count(*) FROM gadget_instance g JOIN board b ON b.id = g.board_id "
                    + "WHERE b.organization_id = 'default'")).isZero();
            assertThatThrownBy(() -> execute(connection, "INSERT INTO board (id, title, state, version, creation_date, "
                    + "last_update, organization_id) VALUES ('rls-probe', 'Probe', 'DRAFT', 1, now(), now(), 'default')"))
                    .hasMessageContaining("row-level security");
            assertThat(execute(connection, "UPDATE board SET title = 'Taken' WHERE organization_id = 'default'")).isZero();
            assertThat(execute(connection, "DELETE FROM board WHERE organization_id = 'default'")).isZero();

            set(connection, "default");
            assertThat(count(connection, "SELECT count(*) FROM board WHERE organization_id = 'default'")).isPositive();

            set(connection, "");
            assertThat(count(connection, "SELECT count(*) FROM board")).as("nobody sees nothing").isZero();
        }
    }

    @Test
    void anOrganizationsServicesAreItsOwn() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            set(connection, "default");
            execute(connection, "INSERT INTO endpoint (id, organization_id, name, address, description, tags, auth_type, "
                    + "last_update) VALUES ('rls-endpoint', 'default', 'Probe', '/demo', '', '[]', 'none', now())");
            execute(connection, "INSERT INTO dataset (id, organization_id, owner_id, definition, last_update) "
                    + "VALUES ('rls-dataset', 'default', 'someone', '{}', now())");
            execute(connection, "INSERT INTO approved_host (organization_id, host, approved_by, approved_at) "
                    + "VALUES ('default', 'rls.example', 'someone', now())");
            for (String table : new String[] { "endpoint", "dataset", "approved_host" }) {
                set(connection, "globex");
                assertThat(count(connection, "SELECT count(*) FROM " + table + " WHERE organization_id = 'default'"))
                        .as(table).isZero();
                assertThat(execute(connection, "DELETE FROM " + table + " WHERE organization_id = 'default'")).isZero();
                set(connection, "default");
                assertThat(count(connection, "SELECT count(*) FROM " + table)).as(table).isPositive();
            }
            execute(connection, "DELETE FROM endpoint WHERE id = 'rls-endpoint'");
            execute(connection, "DELETE FROM dataset WHERE id = 'rls-dataset'");
            execute(connection, "DELETE FROM approved_host WHERE host = 'rls.example'");
        }
    }

    @Test
    void theAuditTrailCanBeAddedToButNotChangedOrRemoved() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            set(connection, "");
            execute(connection, "INSERT INTO audit_event (id, occurred_at, action, outcome) VALUES "
                    + "('rls-audit', now(), 'identity.sign-in-failed', 'refused')");
            set(connection, "*");
            assertThat(execute(connection, "UPDATE audit_event SET action = 'nothing' WHERE id = 'rls-audit'")).isZero();
            assertThat(execute(connection, "DELETE FROM audit_event WHERE id = 'rls-audit'")).isZero();
            assertThat(count(connection, "SELECT count(*) FROM audit_event WHERE id = 'rls-audit'")).isOne();
        }
    }

    @Test
    void eachConnectionCarriesTheOrganizationOfTheWorkOnItsThread() throws Exception {
        assertThat(setting()).as("outside any request: the system").isEqualTo("*");

        String carol = identities.userByEmail("carol@globex.example").orElseThrow().id();
        Actor carolActor = actors.resolve(carol, Map.of()).orElseThrow();
        assertThat(ActingAs.actor(carolActor, this::settingUnchecked)).isEqualTo("globex");

        String[] inRequest = new String[1];
        TenantOfThisThread.markRequest(new MockHttpServletRequest(), new MockHttpServletResponse(),
                new MockFilterChain() {
                    @Override
                    public void doFilter(jakarta.servlet.ServletRequest request,
                            jakarta.servlet.ServletResponse response) {
                        inRequest[0] = settingUnchecked();
                    }
                });
        assertThat(inRequest[0]).as("a request with nobody signed in").isEmpty();
    }

    @Test
    void aPlatformAdminSeesEveryOrganization() {
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        beans.addBean("actors", (ActorResolver) (subject, claims) -> Optional.of(
                new Actor(subject, "default", "Pat", Set.of(Role.PLATFORM_ADMIN))));
        TenantOfThisThread tenant = new TenantOfThisThread(beans.getBeanProvider(ActorResolver.class));
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("someone", null, java.util.List.of()));
        try {
            assertThat(tenant.get()).isEqualTo("*");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private String settingUnchecked() {
        try {
            return setting();
        } catch (SQLException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private String setting() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            return text(connection, "SELECT current_setting('" + TenantDataSource.SETTING + "', true)");
        }
    }

    private static void set(Connection connection, String organization) throws SQLException {
        try (PreparedStatement set = connection.prepareStatement("SELECT set_config('armature.organization', ?, false)")) {
            set.setString(1, organization);
            set.execute();
        }
    }

    private static String text(Connection connection, String sql) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(sql); ResultSet row = query.executeQuery()) {
            row.next();
            return row.getString(1);
        }
    }

    private static long count(Connection connection, String sql) throws SQLException {
        return Long.parseLong(text(connection, sql));
    }

    private static int execute(Connection connection, String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            return statement.executeUpdate();
        }
    }
}
