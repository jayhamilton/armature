package com.addf.backend.armature.identity.internal;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.addf.backend.armature.identity.ProtectedResourceRemoved;

/** Removes every role assignment on a resource once the resource is gone, so a share never outlives its board. */
@Component
class RemovedResourceListener {

    private final RoleAssignmentStore assignments;

    RemovedResourceListener(RoleAssignmentStore assignments) {
        this.assignments = assignments;
    }

    @EventListener
    void on(ProtectedResourceRemoved removed) {
        assignments.revokeAllOn(removed.scope(), removed.id());
    }
}
