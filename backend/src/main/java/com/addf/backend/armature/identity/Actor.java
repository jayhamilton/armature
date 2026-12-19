package com.addf.backend.armature.identity;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Who is calling: a person, in the one organization that is their tenant. Every board belongs to
 * an organization, and an actor only ever reaches its own organization's boards.
 *
 * <p>Roles arrive in INC-01c2, with {@code AccessPolicy}; until then belonging to the organization
 * is the whole rule.
 */
@ValueObject
public record Actor(String userId, String organizationId, String displayName) {
}
