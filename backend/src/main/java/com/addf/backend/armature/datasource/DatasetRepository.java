package com.addf.backend.armature.datasource;

import java.util.List;
import java.util.Optional;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Where datasets are kept: in PostgreSQL on the {@code postgres} profile, otherwise in memory. */
@SecondaryPort
public interface DatasetRepository {

    Optional<Dataset> findById(String id);

    /** An organization's datasets, by name. */
    List<Dataset> findByOrganization(String organizationId);

    /** Keeps a new dataset, or a changed one in place of the one with its id. */
    Dataset save(Dataset dataset);

    void deleteById(String id);
}
