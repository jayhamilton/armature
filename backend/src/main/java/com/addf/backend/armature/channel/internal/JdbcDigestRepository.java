package com.addf.backend.armature.channel.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.addf.backend.armature.channel.Digest;
import com.addf.backend.armature.channel.DigestRepository;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Digests in PostgreSQL (migration V12), on the {@code postgres} profile. */
@SecondaryAdapter
@Repository
@Profile("postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class JdbcDigestRepository implements DigestRepository {

    private static final TypeReference<List<String>> CHANNELS = new TypeReference<>() {
    };
    private static final String SELECT = "SELECT id, organization_id, owner_id, board_id, schedule::text AS schedule, "
            + "channels::text AS channels, creation_date, next_run, last_run::text AS last_run FROM digest";

    private final JdbcClient jdbc;
    private final JsonMapper json;

    JdbcDigestRepository(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public Optional<Digest> findById(String id) {
        return jdbc.sql(SELECT + " WHERE id = ?").param(id).query(this::digest).optional();
    }

    @Override
    public List<Digest> findByOwner(String organizationId, String ownerId) {
        return jdbc.sql(SELECT + " WHERE organization_id = ? AND owner_id = ? ORDER BY creation_date")
                .params(organizationId, ownerId).query(this::digest).list();
    }

    @Override
    public List<Digest> findDue(Instant now) {
        return jdbc.sql(SELECT + " WHERE next_run <= ? ORDER BY next_run").param(Timestamp.from(now))
                .query(this::digest).list();
    }

    @Override
    public Digest save(Digest digest) {
        jdbc.sql("INSERT INTO digest (id, organization_id, owner_id, board_id, schedule, channels, creation_date, "
                + "next_run, last_run) VALUES (?, ?, ?, ?, CAST(? AS jsonb), CAST(? AS jsonb), ?, ?, CAST(? AS jsonb)) "
                + "ON CONFLICT (id) DO UPDATE SET schedule = EXCLUDED.schedule, channels = EXCLUDED.channels, "
                + "next_run = EXCLUDED.next_run, last_run = EXCLUDED.last_run")
                .params(digest.id(), digest.organizationId(), digest.ownerId(), digest.boardId(),
                        json.writeValueAsString(digest.schedule()), json.writeValueAsString(digest.channels()),
                        Timestamp.from(digest.creationDate()), Timestamp.from(digest.nextRun()),
                        digest.lastRun() == null ? null : json.writeValueAsString(digest.lastRun()))
                .update();
        return digest;
    }

    @Override
    public void delete(String id) {
        jdbc.sql("DELETE FROM digest WHERE id = ?").param(id).update();
    }

    private Digest digest(ResultSet row, int number) throws SQLException {
        String lastRun = row.getString("last_run");
        return new Digest(row.getString("id"), row.getString("owner_id"), row.getString("organization_id"),
                row.getString("board_id"), json.readValue(row.getString("schedule"), Digest.Schedule.class),
                json.readValue(row.getString("channels"), CHANNELS), row.getTimestamp("creation_date").toInstant(),
                row.getTimestamp("next_run").toInstant(),
                lastRun == null ? null : json.readValue(lastRun, Digest.Run.class));
    }
}
