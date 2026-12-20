package com.addf.backend.armature.identity.internal;

import com.addf.backend.armature.identity.Role;
import com.addf.backend.armature.identity.Scope;

/**
 * A user holds a role at one scope: on a board, in an organization, or on the platform. Sharing a
 * board (INC-01c3) is simply one of these at board scope.
 *
 * @param scopeId the board or organization id, or {@link Scope#PLATFORM_ID}
 */
public record RoleAssignment(String userId, Role role, String scopeId) {

    public Scope scope() {
        return role.scope();
    }

    public static RoleAssignment onPlatform(String userId, Role role) {
        return new RoleAssignment(userId, role, Scope.PLATFORM_ID);
    }
}
