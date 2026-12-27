package com.addf.backend.armature.datasource;

import java.time.Instant;
import java.util.List;

import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;

/**
 * An endpoint an organization's administrator defined (SPEC-INC-14, 14c). Its credential is not here: only
 * {@link EndpointRepository#credential} answers it, so that listing endpoints never touches a secret.
 *
 * @param id a UUID
 * @param organizationId whose it is: only its gadgets and datasets can read through it
 */
@AggregateRoot
public record SavedEndpoint(@Identity String id, String organizationId, String name, String address, String description,
        List<EndpointTag> tags, String authType, String authHeaderName, String credentialUser, Instant lastUpdate) {
}
