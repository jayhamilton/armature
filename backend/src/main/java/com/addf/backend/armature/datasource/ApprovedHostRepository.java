package com.addf.backend.armature.datasource;

import java.util.List;
import java.util.Optional;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

/** Where approvals are kept: in PostgreSQL on the {@code postgres} profile, otherwise in memory. */
@SecondaryPort
public interface ApprovedHostRepository {

    Optional<ApprovedHost> find(String organizationId, String host);

    /** An organization's approvals, by host. */
    List<ApprovedHost> findByOrganization(String organizationId);

    /** Keeps an approval; one that is there already stays as it was. */
    void save(ApprovedHost approval);

    void delete(String organizationId, String host);
}
