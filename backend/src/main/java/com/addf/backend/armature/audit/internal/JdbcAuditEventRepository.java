package com.addf.backend.armature.audit.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

import com.addf.backend.armature.audit.AuditEvent;
import com.addf.backend.armature.audit.AuditEventRepository;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The audit trail in PostgreSQL (migration V13), on the {@code postgres} profile. Inserts and reads only. */
@SecondaryAdapter
@Repository
@Profile("postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class JdbcAuditEventRepository implements AuditEventRepository {

    private static final String SELECT = "SELECT id, occurred_at, organization_id, actor_id, actor_name, peer, action, "
            + "outcome, resource_type, resource_id, detail FROM audit_event";

    private final JdbcClient jdbc;

    JdbcAuditEventRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void append(AuditEvent event) {
        jdbc.sql("INSERT INTO audit_event (id, occurred_at, organization_id, actor_id, actor_name, peer, action, outcome, "
                + "resource_type, resource_id, detail) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
                .params(event.id(), Timestamp.from(event.occurredAt()), event.organizationId(), event.actorId(),
                        event.actorName(), event.peer(), event.action(), event.outcome().code(), event.resourceType(),
                        event.resourceId(), event.detail())
                .update();
    }

    @Override
    public Optional<AuditEvent> findById(String id) {
        return jdbc.sql(SELECT + " WHERE id = ?").param(id).query(JdbcAuditEventRepository::event).optional();
    }

    @Override
    public List<AuditEvent> newest(String organizationId, int max) {
        if (organizationId == null) {
            return jdbc.sql(SELECT + " ORDER BY occurred_at DESC, seq DESC LIMIT ?").param(max)
                    .query(JdbcAuditEventRepository::event).list();
        }
        return jdbc.sql(SELECT + " WHERE organization_id = ? ORDER BY occurred_at DESC, seq DESC LIMIT ?")
                .params(organizationId, max).query(JdbcAuditEventRepository::event).list();
    }

    private static AuditEvent event(ResultSet row, int number) throws SQLException {
        return new AuditEvent(row.getString("id"), row.getTimestamp("occurred_at").toInstant(),
                row.getString("organization_id"), row.getString("actor_id"), row.getString("actor_name"),
                row.getString("peer"), row.getString("action"), AuditEvent.Outcome.fromCode(row.getString("outcome")),
                row.getString("resource_type"), row.getString("resource_id"), row.getString("detail"));
    }
}
