package com.addf.backend.armature.identity;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * What {@link AccessPolicy} needs to know about a resource to decide: what it is, whose it is, and
 * which state it is in. The module that owns the resource builds it, so identity never reads
 * another module's aggregates.
 *
 * @param type the resource's {@code @type}, for example {@code Board}
 * @param ownerId the person who holds the Owner role on it by ownership; {@code null} when nobody does
 * @param state the lifecycle state, for example {@code DRAFT}; unused until INC-02 adds lifecycle rules
 */
@ValueObject
public record ProtectedResource(String type, String id, String organizationId, String ownerId, String state) {

    public ProtectedResource {
        if (organizationId == null || organizationId.isBlank()) {
            throw new IllegalArgumentException("A protected resource belongs to an organization");
        }
    }

    public boolean ownedBy(String userId) {
        return ownerId != null && ownerId.equals(userId);
    }
}
