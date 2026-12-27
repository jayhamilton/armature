package com.addf.backend.armature.datasource.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

import com.addf.backend.armature.datasource.EndpointRepository;
import com.addf.backend.armature.datasource.EndpointTag;
import com.addf.backend.armature.datasource.SavedEndpoint;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Endpoints in PostgreSQL (migration V18), on the {@code postgres} profile. The credential column holds what
 * {@link CredentialCipher} made of it, and only {@link #credential} reads it.
 */
@SecondaryAdapter
@Repository
@Profile("postgres")
class JdbcEndpointRepository implements EndpointRepository {

    private static final String SELECT = "SELECT id, organization_id, name, address, description, tags::text AS tags, "
            + "auth_type, auth_header_name, credential_user, last_update FROM endpoint";
    private static final TypeReference<List<EndpointTag>> TAGS = new TypeReference<>() {
    };

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final CredentialCipher cipher;

    JdbcEndpointRepository(JdbcClient jdbc, JsonMapper json, CredentialCipher cipher) {
        this.jdbc = jdbc;
        this.json = json;
        this.cipher = cipher;
    }

    @Override
    public Optional<SavedEndpoint> findById(String id) {
        return jdbc.sql(SELECT + " WHERE id = ?").param(id).query(this::endpoint).optional();
    }

    @Override
    public List<SavedEndpoint> findByOrganization(String organizationId) {
        return jdbc.sql(SELECT + " WHERE organization_id = ?").param(organizationId).query(this::endpoint).list();
    }

    @Override
    public Optional<String> credential(String id) {
        return jdbc.sql("SELECT credential FROM endpoint WHERE id = ? AND credential IS NOT NULL").param(id)
                .query(String.class).optional().map(encrypted -> cipher.decrypt(encrypted, id));
    }

    @Override
    public SavedEndpoint save(SavedEndpoint endpoint, String credential) {
        jdbc.sql("INSERT INTO endpoint (id, organization_id, name, address, description, tags, auth_type, "
                + "auth_header_name, credential_user, credential, last_update) "
                + "VALUES (?, ?, ?, ?, ?, CAST(? AS jsonb), ?, ?, ?, ?, ?) ON CONFLICT (id) DO UPDATE SET "
                + "name = EXCLUDED.name, address = EXCLUDED.address, description = EXCLUDED.description, "
                + "tags = EXCLUDED.tags, auth_type = EXCLUDED.auth_type, "
                + "auth_header_name = EXCLUDED.auth_header_name, credential_user = EXCLUDED.credential_user, "
                + "credential = EXCLUDED.credential, last_update = EXCLUDED.last_update")
                .params(endpoint.id(), endpoint.organizationId(), endpoint.name(), endpoint.address(),
                        endpoint.description(), json.writeValueAsString(endpoint.tags()), endpoint.authType(),
                        endpoint.authHeaderName(), endpoint.credentialUser(),
                        credential == null ? null : cipher.encrypt(credential, endpoint.id()),
                        Timestamp.from(endpoint.lastUpdate()))
                .update();
        return endpoint;
    }

    @Override
    public void deleteById(String id) {
        jdbc.sql("DELETE FROM endpoint WHERE id = ?").param(id).update();
    }

    private SavedEndpoint endpoint(ResultSet row, int number) throws SQLException {
        return new SavedEndpoint(row.getString("id"), row.getString("organization_id"), row.getString("name"),
                row.getString("address"), row.getString("description"), json.readValue(row.getString("tags"), TAGS),
                row.getString("auth_type"), row.getString("auth_header_name"), row.getString("credential_user"),
                row.getTimestamp("last_update").toInstant());
    }
}
