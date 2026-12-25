package com.addf.backend.armature.capability.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.addf.backend.armature.capability.Capability;
import com.addf.backend.armature.capability.CapabilityChangedException;
import com.addf.backend.armature.capability.CapabilityFailure;
import com.addf.backend.armature.capability.CapabilityLifecycle;
import com.addf.backend.armature.capability.CapabilityManifest;
import com.addf.backend.armature.capability.CapabilityRepository;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Capabilities in PostgreSQL (migration V9), on the {@code postgres} profile. Plain SQL through
 * {@link JdbcClient}; the manifest and the settings are JSONB, and a save is a compare and set on
 * {@code version}, as for boards and pinned answers.
 */
@SecondaryAdapter
@Repository
@Profile("postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class JdbcCapabilityRepository implements CapabilityRepository {

    private static final String SELECT = "SELECT id, manifest::text AS manifest, state, failure::text AS failure, "
            + "configuration::text AS configuration, version, registered_at, last_update FROM capability";
    private static final TypeReference<LinkedHashMap<String, Object>> SETTINGS = new TypeReference<>() {
    };

    private final JdbcClient jdbc;
    private final CapabilityLifecycle lifecycle;
    private final JsonMapper json;

    JdbcCapabilityRepository(JdbcClient jdbc, CapabilityLifecycle lifecycle, JsonMapper json) {
        this.jdbc = jdbc;
        this.lifecycle = lifecycle;
        this.json = json;
    }

    @Override
    public Optional<Capability> findById(String id) {
        return jdbc.sql(SELECT + " WHERE id = ?").param(id).query(this::capability).optional();
    }

    @Override
    public List<Capability> findAll() {
        return jdbc.sql(SELECT + " ORDER BY id").query(this::capability).list();
    }

    @Override
    public Capability save(Capability capability) {
        String failure = capability.failure() == null ? null : json.writeValueAsString(capability.failure());
        String manifest = json.writeValueAsString(capability.document());
        String configuration = json.writeValueAsString(capability.configuration());
        int saved;
        if (capability.version() == 1) {
            try {
                saved = jdbc.sql("INSERT INTO capability (id, manifest, state, failure, configuration, version, "
                        + "registered_at, last_update) VALUES (?, CAST(? AS jsonb), ?, CAST(? AS jsonb), CAST(? AS jsonb), "
                        + "?, ?, ?)")
                        .params(capability.id(), manifest, capability.state().name(), failure, configuration,
                                capability.version(), Timestamp.from(capability.registeredAt()),
                                Timestamp.from(capability.lastUpdate()))
                        .update();
            } catch (DuplicateKeyException e) {
                saved = 0;
            }
        } else {
            saved = jdbc.sql("UPDATE capability SET manifest = CAST(? AS jsonb), state = ?, failure = CAST(? AS jsonb), "
                    + "configuration = CAST(? AS jsonb), version = ?, last_update = ? WHERE id = ? AND version = ?")
                    .params(manifest, capability.state().name(), failure, configuration, capability.version(),
                            Timestamp.from(capability.lastUpdate()), capability.id(), capability.version() - 1)
                    .update();
        }
        if (saved != 1) {
            throw new CapabilityChangedException(capability.id());
        }
        return capability;
    }

    @Override
    public void delete(String id) {
        jdbc.sql("DELETE FROM capability WHERE id = ?").param(id).update();
    }

    private Capability capability(ResultSet row, int number) throws SQLException {
        JsonNode document = json.readTree(row.getString("manifest"));
        String failure = row.getString("failure");
        Map<String, Object> configuration = json.readValue(row.getString("configuration"), SETTINGS);
        return new Capability(row.getString("id"), json.treeToValue(document, CapabilityManifest.class), document,
                lifecycle.state(row.getString("state")),
                failure == null ? null : json.readValue(failure, CapabilityFailure.class), configuration,
                row.getLong("version"), row.getTimestamp("registered_at").toInstant(),
                row.getTimestamp("last_update").toInstant());
    }
}
