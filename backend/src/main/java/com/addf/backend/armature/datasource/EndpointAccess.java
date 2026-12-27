package com.addf.backend.armature.datasource;

import com.addf.backend.armature.identity.AccessPolicy;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Permission;
import com.addf.backend.armature.identity.ProtectedResource;
import com.addf.backend.armature.problem.NotPermittedException;
import org.springframework.stereotype.Component;

/**
 * Who may connect an organization to services: define its endpoints and approve their hosts (SPEC-INC-14, decision 15).
 * That is its administrator ({@code org:manage}) or a Capability Admin ({@code capability:manage}), each for the
 * organization they are in.
 */
@Component
class EndpointAccess {

    private final AccessPolicy access;

    EndpointAccess(AccessPolicy access) {
        this.access = access;
    }

    boolean mayManage(Actor actor) {
        ProtectedResource organization = new ProtectedResource("Endpoint", "any", actor.organizationId(), null, null);
        return access.permits(actor, Permission.ORG_MANAGE, organization)
                || access.permits(actor, Permission.CAPABILITY_MANAGE, organization);
    }

    void requireManage(Actor actor) {
        if (!mayManage(actor)) {
            throw new NotPermittedException("Connecting your organization to a service needs the 'org:manage' or the "
                    + "'capability:manage' permission, and you have neither.");
        }
    }
}
