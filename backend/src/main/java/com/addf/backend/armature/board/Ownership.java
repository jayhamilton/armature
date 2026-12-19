package com.addf.backend.armature.board;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Whose a board is: the organization it belongs to (its tenant), and the person who made it. Set
 * once when the board is created and never changed by a patch.
 *
 * @param ownerId the creator's user id; {@code null} for boards that existed before identity (INC-01c)
 */
@ValueObject
public record Ownership(String organizationId, String ownerId) {

    public Ownership {
        if (organizationId == null || organizationId.isBlank()) {
            throw new IllegalArgumentException("A board belongs to an organization");
        }
    }

    public boolean belongsTo(String organization) {
        return organizationId.equals(organization);
    }
}
