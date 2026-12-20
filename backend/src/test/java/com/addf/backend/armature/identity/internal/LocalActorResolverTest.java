package com.addf.backend.armature.identity.internal;

import java.util.Map;
import java.util.Set;

import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.ActorResolverContract;
import com.addf.backend.armature.identity.Role;

/** Armature's own issuer: the subject is a user id, and the organization and roles come from the stores. */
class LocalActorResolverTest extends ActorResolverContract {

    private final InMemoryIdentityStore store = new InMemoryIdentityStore();
    private final InMemoryRoleAssignmentStore assignments = new InMemoryRoleAssignmentStore(store);

    LocalActorResolverTest() {
        store.save(new Organization("globex", "Globex"));
        store.save(new UserAccount("carol-id", "globex", "carol@globex.example", "Carol", "{noop}x", true));
        store.save(new UserAccount("gone-id", "globex", "gone@globex.example", "Gone", "{noop}x", false));
        assignments.assign(new RoleAssignment("carol-id", Role.ORG_ADMIN, "globex"));
        assignments.assign(RoleAssignment.onPlatform("carol-id", Role.CAPABILITY_ADMIN));
        // Neither travels on the actor: a role in another organization, and a role on one board.
        assignments.assign(new RoleAssignment("carol-id", Role.SUPPORT_AGENT, "default"));
        assignments.assign(new RoleAssignment("carol-id", Role.VIEWER, "some-board"));
    }

    @Override
    protected ActorResolver resolver() {
        return new LocalActorResolver(store, assignments);
    }

    @Override
    protected Map<String, Object> knownUserClaims() {
        // A token's org claim is ignored: the store is the truth, so moving a user takes effect at once.
        return Map.of("sub", "carol-id", "org", "default");
    }

    @Override
    protected Actor expectedActor() {
        return new Actor("carol-id", "globex", "Carol", Set.of(Role.ORG_ADMIN, Role.CAPABILITY_ADMIN));
    }

    @Override
    protected Map<String, Object> disabledUserClaims() {
        return Map.of("sub", "gone-id");
    }
}
