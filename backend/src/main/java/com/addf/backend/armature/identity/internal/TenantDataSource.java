package com.addf.backend.armature.identity.internal;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.function.Supplier;

import javax.sql.DataSource;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.springframework.jdbc.datasource.DelegatingDataSource;

/**
 * Tells PostgreSQL whose rows each connection may see (SPEC-INC-10, 10b): every connection taken from the pool gets
 * {@code armature.organization} set before Armature uses it, and the row level security policies of migration V14
 * do the rest.
 *
 * <h2>Pattern</h2>
 * Decorator: the same {@link DataSource}, with one step added to {@code getConnection}.
 *
 * <h2>Principle</h2>
 * Open/closed: no repository changes to be held to its tenant; each still writes the plain SQL it did.
 *
 * <h2>Why here</h2>
 * The tenant rule is checked in the application already ({@code AccessPolicy}); row level security checks it again
 * where the rows are, so a query that forgets to filter by organization still returns only the caller's rows.
 *
 * <h2>How to extend</h2>
 * A new table with an {@code organization_id} gets a policy in a migration, as V14's tables do; nothing here changes.
 *
 * <h2>See also</h2>
 * {@code docs/security/row-level-security.md}, {@link TenantOfThisThread}.
 */
@DesignPattern(pattern = Pattern.DECORATOR, role = "Decorator", doc = "docs/patterns/decorator.md")
@SolidPrinciple(value = Principle.OPEN_CLOSED, note = "Repositories keep their SQL; the connection carries the tenant.")
public final class TenantDataSource extends DelegatingDataSource {

    /** The setting the policies read. */
    public static final String SETTING = "armature.organization";

    private final Supplier<String> tenant;

    public TenantDataSource(DataSource target, Supplier<String> tenant) {
        super(target);
        this.tenant = tenant;
    }

    @Override
    public Connection getConnection() throws SQLException {
        return scoped(super.getConnection());
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return scoped(super.getConnection(username, password));
    }

    private Connection scoped(Connection connection) throws SQLException {
        try (PreparedStatement set = connection.prepareStatement("SELECT set_config('" + SETTING + "', ?, false)")) {
            set.setString(1, tenant.get());
            set.execute();
            return connection;
        } catch (SQLException | RuntimeException failure) {
            connection.close();
            throw failure;
        }
    }
}
