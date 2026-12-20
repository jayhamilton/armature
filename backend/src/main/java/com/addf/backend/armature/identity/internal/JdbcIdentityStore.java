package com.addf.backend.armature.identity.internal;

import java.util.List;
import java.util.Optional;

import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;

/**
 * Users and organizations in PostgreSQL (migration V2), on the {@code postgres} profile. Plain SQL
 * through {@link JdbcClient}: two small tables with no aggregate to map, so the SQL is the clearest
 * thing to show.
 */
@SecondaryAdapter
@Repository
@Profile("postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class JdbcIdentityStore implements IdentityStore {

    private static final String USER_COLUMNS = "id, organization_id, email, display_name, password_hash, enabled";

    private final JdbcClient jdbc;

    JdbcIdentityStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<UserAccount> userById(String id) {
        return jdbc.sql("SELECT " + USER_COLUMNS + " FROM user_account WHERE id = ?")
                .param(id).query(UserAccount.class).optional();
    }

    @Override
    public Optional<UserAccount> userByEmail(String email) {
        return jdbc.sql("SELECT " + USER_COLUMNS + " FROM user_account WHERE lower(email) = lower(?)")
                .param(email).query(UserAccount.class).optional();
    }

    @Override
    public List<UserAccount> usersInOrganization(String organizationId) {
        return jdbc.sql("SELECT " + USER_COLUMNS + " FROM user_account WHERE organization_id = ? ORDER BY lower(email)")
                .param(organizationId).query(UserAccount.class).list();
    }

    @Override
    public Optional<Organization> organization(String id) {
        return jdbc.sql("SELECT id, name FROM organization WHERE id = ?").param(id).query(Organization.class)
                .optional();
    }

    @Override
    public void save(Organization organization) {
        jdbc.sql("INSERT INTO organization (id, name) VALUES (?, ?) ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name")
                .params(organization.id(), organization.name()).update();
    }

    @Override
    public void save(UserAccount user) {
        try {
            jdbc.sql("""
                    INSERT INTO user_account (id, organization_id, email, display_name, password_hash, enabled)
                    VALUES (?, ?, ?, ?, ?, ?)
                    ON CONFLICT (id) DO UPDATE SET organization_id = EXCLUDED.organization_id,
                        email = EXCLUDED.email, display_name = EXCLUDED.display_name,
                        password_hash = EXCLUDED.password_hash, enabled = EXCLUDED.enabled
                    """)
                    .params(user.id(), user.organizationId(), user.email(), user.displayName(), user.passwordHash(),
                            user.enabled())
                    .update();
        } catch (DataIntegrityViolationException refused) {
            throw new IllegalArgumentException("Cannot save user " + user.email() + ": " + refused.getMostSpecificCause()
                    .getMessage(), refused);
        }
    }
}
