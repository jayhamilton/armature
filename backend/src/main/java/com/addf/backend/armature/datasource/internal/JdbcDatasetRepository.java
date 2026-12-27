package com.addf.backend.armature.datasource.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

import com.addf.backend.armature.datasource.Dataset;
import com.addf.backend.armature.datasource.DatasetRepository;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/** Datasets in PostgreSQL (migration V18), on the {@code postgres} profile; the definition is JSONB. */
@SecondaryAdapter
@Repository
@Profile("postgres")
class JdbcDatasetRepository implements DatasetRepository {

    private static final String SELECT = "SELECT id, organization_id, owner_id, definition::text AS definition, "
            + "last_update FROM dataset";

    private final JdbcClient jdbc;
    private final JsonMapper json;

    JdbcDatasetRepository(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public Optional<Dataset> findById(String id) {
        return jdbc.sql(SELECT + " WHERE id = ?").param(id).query(this::dataset).optional();
    }

    @Override
    public List<Dataset> findByOrganization(String organizationId) {
        return jdbc.sql(SELECT + " WHERE organization_id = ? ORDER BY lower(definition ->> 'name'), id")
                .param(organizationId).query(this::dataset).list();
    }

    @Override
    public Dataset save(Dataset dataset) {
        jdbc.sql("INSERT INTO dataset (id, organization_id, owner_id, definition, last_update) "
                + "VALUES (?, ?, ?, CAST(? AS jsonb), ?) ON CONFLICT (id) DO UPDATE SET "
                + "definition = EXCLUDED.definition, last_update = EXCLUDED.last_update")
                .params(dataset.id(), dataset.organizationId(), dataset.ownerId(),
                        json.writeValueAsString(dataset.definition()), Timestamp.from(dataset.lastUpdate()))
                .update();
        return dataset;
    }

    @Override
    public void deleteById(String id) {
        jdbc.sql("DELETE FROM dataset WHERE id = ?").param(id).update();
    }

    private Dataset dataset(ResultSet row, int number) throws SQLException {
        return new Dataset(row.getString("id"), row.getString("organization_id"), row.getString("owner_id"),
                json.readValue(row.getString("definition"), Dataset.Definition.class),
                row.getTimestamp("last_update").toInstant());
    }
}
