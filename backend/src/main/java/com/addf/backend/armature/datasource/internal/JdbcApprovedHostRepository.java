package com.addf.backend.armature.datasource.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

import com.addf.backend.armature.datasource.ApprovedHost;
import com.addf.backend.armature.datasource.ApprovedHostRepository;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Approved hosts in PostgreSQL (migration V18), on the {@code postgres} profile. */
@SecondaryAdapter
@Repository
@Profile("postgres")
class JdbcApprovedHostRepository implements ApprovedHostRepository {

    private static final String SELECT = "SELECT organization_id, host, approved_by, approved_at FROM approved_host "
            + "WHERE organization_id = ?";

    private final JdbcClient jdbc;

    JdbcApprovedHostRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<ApprovedHost> find(String organizationId, String host) {
        return jdbc.sql(SELECT + " AND host = ?").params(organizationId, host)
                .query(JdbcApprovedHostRepository::approval).optional();
    }

    @Override
    public List<ApprovedHost> findByOrganization(String organizationId) {
        return jdbc.sql(SELECT + " ORDER BY host COLLATE \"C\"").param(organizationId)
                .query(JdbcApprovedHostRepository::approval).list();
    }

    @Override
    public void save(ApprovedHost approval) {
        jdbc.sql("INSERT INTO approved_host (organization_id, host, approved_by, approved_at) VALUES (?, ?, ?, ?) "
                + "ON CONFLICT (organization_id, host) DO NOTHING")
                .params(approval.organizationId(), approval.host(), approval.approvedBy(),
                        Timestamp.from(approval.approvedAt()))
                .update();
    }

    @Override
    public void delete(String organizationId, String host) {
        jdbc.sql("DELETE FROM approved_host WHERE organization_id = ? AND host = ?").params(organizationId, host).update();
    }

    private static ApprovedHost approval(ResultSet row, int number) throws SQLException {
        return new ApprovedHost(row.getString("organization_id"), row.getString("host"), row.getString("approved_by"),
                row.getTimestamp("approved_at").toInstant());
    }
}
