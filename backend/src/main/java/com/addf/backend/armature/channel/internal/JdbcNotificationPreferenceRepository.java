package com.addf.backend.armature.channel.internal;

import java.util.List;
import java.util.Optional;

import com.addf.backend.armature.channel.NotificationPreference;
import com.addf.backend.armature.channel.NotificationPreferenceRepository;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Notification preferences in PostgreSQL (migration V11), on the {@code postgres} profile. */
@SecondaryAdapter
@Repository
@Profile("postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class JdbcNotificationPreferenceRepository implements NotificationPreferenceRepository {

    private static final TypeReference<List<NotificationPreference.Entry>> ENTRIES = new TypeReference<>() {
    };

    private final JdbcClient jdbc;
    private final JsonMapper json;

    JdbcNotificationPreferenceRepository(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public Optional<NotificationPreference> findByOwner(String ownerId) {
        return jdbc.sql("SELECT owner_id, organization_id, channels::text AS channels FROM notification_preference "
                + "WHERE owner_id = ?").param(ownerId)
                .query((row, number) -> new NotificationPreference(row.getString("owner_id"),
                        row.getString("organization_id"), json.readValue(row.getString("channels"), ENTRIES)))
                .optional();
    }

    @Override
    public NotificationPreference save(NotificationPreference preference) {
        jdbc.sql("INSERT INTO notification_preference (owner_id, organization_id, channels) VALUES (?, ?, CAST(? AS jsonb)) "
                + "ON CONFLICT (owner_id) DO UPDATE SET organization_id = EXCLUDED.organization_id, "
                + "channels = EXCLUDED.channels")
                .params(preference.ownerId(), preference.organizationId(), json.writeValueAsString(preference.channels()))
                .update();
        return preference;
    }
}
