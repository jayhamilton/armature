package com.addf.backend.armature.datasource;

import java.util.List;
import java.util.Optional;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Where endpoints are kept: in PostgreSQL on the {@code postgres} profile, otherwise in memory. */
@SecondaryPort
public interface EndpointRepository {

    Optional<SavedEndpoint> findById(String id);

    List<SavedEndpoint> findByOrganization(String organizationId);

    /**
     * An endpoint's key or password, when it has one.
     *
     * @throws DataSourceUnavailableException when it is kept but cannot be read with this installation's key
     */
    Optional<String> credential(String id);

    /**
     * Keeps a new endpoint, or a changed one in place of the one with its id.
     *
     * @param credential its key or password, replacing any before; {@code null} for none
     */
    SavedEndpoint save(SavedEndpoint endpoint, String credential);

    void deleteById(String id);
}
