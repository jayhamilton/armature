package com.addf.backend.armature.answer.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

import com.addf.backend.armature.answer.PinnedAnswer;
import com.addf.backend.armature.answer.PinnedAnswerChangedException;
import com.addf.backend.armature.answer.PinnedAnswerLifecycle;
import com.addf.backend.armature.answer.PinnedAnswerRepository;
import com.addf.backend.armature.answer.RefreshFailure;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * Pinned answers in PostgreSQL (migration V8), on the {@code postgres} profile. Plain SQL through
 * {@link JdbcClient}; a save is a compare and set on {@code version}, as for boards and compositions.
 */
@SecondaryAdapter
@Repository
@Profile("postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class JdbcPinnedAnswerRepository implements PinnedAnswerRepository {

    private static final String SELECT = "SELECT id, organization_id, owner_id, answer_id, question, board_id, "
            + "gadget_id, state, value::text AS value, refreshed_at, failure::text AS failure, version, creation_date, "
            + "last_update FROM pinned_answer";

    private final JdbcClient jdbc;
    private final PinnedAnswerLifecycle lifecycle;
    private final JsonMapper json;

    JdbcPinnedAnswerRepository(JdbcClient jdbc, PinnedAnswerLifecycle lifecycle, JsonMapper json) {
        this.jdbc = jdbc;
        this.lifecycle = lifecycle;
        this.json = json;
    }

    @Override
    public Optional<PinnedAnswer> findById(String id) {
        return jdbc.sql(SELECT + " WHERE id = ?").param(id).query(this::pinned).optional();
    }

    @Override
    public Optional<PinnedAnswer> findByAnswer(String answerId) {
        return jdbc.sql(SELECT + " WHERE answer_id = ?").param(answerId).query(this::pinned).optional();
    }

    @Override
    public List<PinnedAnswer> findByOwner(String organizationId, String ownerId) {
        return jdbc.sql(SELECT + " WHERE organization_id = ? AND owner_id = ? ORDER BY creation_date DESC")
                .params(organizationId, ownerId).query(this::pinned).list();
    }

    @Override
    public List<PinnedAnswer> findAll() {
        return jdbc.sql(SELECT + " ORDER BY refreshed_at").query(this::pinned).list();
    }

    @Override
    public PinnedAnswer save(PinnedAnswer pinned) {
        String failure = pinned.failure() == null ? null : json.writeValueAsString(pinned.failure());
        int saved;
        if (pinned.version() == 1) {
            try {
                saved = jdbc.sql("INSERT INTO pinned_answer (id, organization_id, owner_id, answer_id, question, "
                        + "board_id, gadget_id, state, value, refreshed_at, failure, version, creation_date, last_update) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb), ?, CAST(? AS jsonb), ?, ?, ?)")
                        .params(pinned.id(), pinned.organizationId(), pinned.ownerId(), pinned.answerId(),
                                pinned.question(), pinned.boardId(), pinned.gadgetId(), pinned.state().name(),
                                json.writeValueAsString(pinned.value()), Timestamp.from(pinned.refreshedAt()), failure,
                                pinned.version(), Timestamp.from(pinned.creationDate()),
                                Timestamp.from(pinned.lastUpdate()))
                        .update();
            } catch (DuplicateKeyException e) {
                saved = 0;
            }
        } else {
            saved = jdbc.sql("UPDATE pinned_answer SET state = ?, value = CAST(? AS jsonb), refreshed_at = ?, "
                    + "failure = CAST(? AS jsonb), version = ?, last_update = ? WHERE id = ? AND version = ?")
                    .params(pinned.state().name(), json.writeValueAsString(pinned.value()),
                            Timestamp.from(pinned.refreshedAt()), failure, pinned.version(),
                            Timestamp.from(pinned.lastUpdate()), pinned.id(), pinned.version() - 1)
                    .update();
        }
        if (saved != 1) {
            throw new PinnedAnswerChangedException(pinned.id());
        }
        return pinned;
    }

    @Override
    public void delete(String id) {
        jdbc.sql("DELETE FROM pinned_answer WHERE id = ?").param(id).update();
    }

    private PinnedAnswer pinned(ResultSet row, int number) throws SQLException {
        String failure = row.getString("failure");
        return new PinnedAnswer(row.getString("id"), row.getString("organization_id"), row.getString("owner_id"),
                row.getString("answer_id"), row.getString("question"), row.getString("board_id"),
                row.getString("gadget_id"), lifecycle.state(row.getString("state")), json.readTree(row.getString("value")),
                row.getTimestamp("refreshed_at").toInstant(),
                failure == null ? null : json.readValue(failure, RefreshFailure.class), row.getLong("version"),
                row.getTimestamp("creation_date").toInstant(), row.getTimestamp("last_update").toInstant());
    }
}
