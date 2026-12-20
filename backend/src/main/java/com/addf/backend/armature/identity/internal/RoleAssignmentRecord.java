package com.addf.backend.armature.identity.internal;

import java.time.Instant;

/**
 * A {@link RoleAssignment} as a store keeps it: with the id that names it in
 * {@code /roleAssignment/{id}} and the time it was made (INC-01c3).
 */
public record RoleAssignmentRecord(String id, RoleAssignment assignment, Instant created) {
}
