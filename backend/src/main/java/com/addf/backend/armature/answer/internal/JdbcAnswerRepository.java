package com.addf.backend.armature.answer.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

import com.addf.backend.armature.answer.Answer;
import com.addf.backend.armature.answer.AnswerGadget;
import com.addf.backend.armature.answer.AnswerRepository;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * Answers in PostgreSQL (migration V7), on the {@code postgres} profile. Plain SQL through
 * {@link JdbcClient}, like the identity stores; the gadget and the value are JSONB.
 */
@SecondaryAdapter
@Repository
@Profile("postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class JdbcAnswerRepository implements AnswerRepository {

    private static final String SELECT = "SELECT id, organization_id, author_id, question, gadget::text AS gadget, "
            + "value::text AS value, answered_at FROM answer";

    private final JdbcClient jdbc;
    private final JsonMapper json;

    JdbcAnswerRepository(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public Optional<Answer> findById(String id) {
        return jdbc.sql(SELECT + " WHERE id = ?").param(id).query(this::answer).optional();
    }

    @Override
    public List<Answer> findByAuthor(String organizationId, String authorId) {
        return jdbc.sql(SELECT + " WHERE organization_id = ? AND author_id = ? ORDER BY answered_at DESC")
                .params(organizationId, authorId).query(this::answer).list();
    }

    @Override
    public Answer save(Answer answer) {
        try {
            jdbc.sql("INSERT INTO answer (id, organization_id, author_id, question, gadget, value, answered_at) "
                    + "VALUES (?, ?, ?, ?, CAST(? AS jsonb), CAST(? AS jsonb), ?)")
                    .params(answer.id(), answer.organizationId(), answer.authorId(), answer.question(),
                            json.writeValueAsString(answer.gadget()), json.writeValueAsString(answer.value()),
                            Timestamp.from(answer.answeredAt()))
                    .update();
            return answer;
        } catch (DuplicateKeyException e) {
            throw new IllegalStateException("Answer " + answer.id() + " is already kept.", e);
        }
    }

    private Answer answer(ResultSet row, int number) throws SQLException {
        return new Answer(row.getString("id"), row.getString("organization_id"), row.getString("author_id"),
                row.getString("question"), json.readValue(row.getString("gadget"), AnswerGadget.class),
                json.readTree(row.getString("value")), row.getTimestamp("answered_at").toInstant());
    }
}
