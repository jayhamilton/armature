package com.addf.backend.armature.identity.internal;

import java.util.Optional;

import com.addf.backend.armature.identity.Appearance;
import com.addf.backend.armature.identity.AppearanceRepository;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Each person's appearance in PostgreSQL (migration V19), on the {@code postgres} profile. */
@SecondaryAdapter
@Repository
@Profile("postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class JdbcAppearanceRepository implements AppearanceRepository {

    private final JdbcClient jdbc;

    JdbcAppearanceRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Appearance> findByOwner(String ownerId) {
        return jdbc.sql("SELECT owner_id, organization_id, theme FROM appearance WHERE owner_id = ?").param(ownerId)
                .query((row, number) -> new Appearance(row.getString("owner_id"), row.getString("organization_id"),
                        row.getString("theme")))
                .optional();
    }

    @Override
    public Appearance save(Appearance appearance) {
        jdbc.sql("INSERT INTO appearance (owner_id, organization_id, theme) VALUES (?, ?, ?) "
                + "ON CONFLICT (owner_id) DO UPDATE SET organization_id = EXCLUDED.organization_id, theme = EXCLUDED.theme")
                .params(appearance.ownerId(), appearance.organizationId(), appearance.theme())
                .update();
        return appearance;
    }
}
