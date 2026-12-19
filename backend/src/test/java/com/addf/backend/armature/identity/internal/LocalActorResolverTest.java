package com.addf.backend.armature.identity.internal;

import java.util.Map;

import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.ActorResolverContract;

/** Armature's own issuer: the subject is a user id, and the organization comes from the store. */
class LocalActorResolverTest extends ActorResolverContract {

    private final InMemoryIdentityStore store = new InMemoryIdentityStore();

    LocalActorResolverTest() {
        store.save(new Organization("globex", "Globex"));
        store.save(new UserAccount("carol-id", "globex", "carol@globex.example", "Carol", "{noop}x", true));
        store.save(new UserAccount("gone-id", "globex", "gone@globex.example", "Gone", "{noop}x", false));
    }

    @Override
    protected ActorResolver resolver() {
        return new LocalActorResolver(store);
    }

    @Override
    protected Map<String, Object> knownUserClaims() {
        // A token's org claim is ignored: the store is the truth, so moving a user takes effect at once.
        return Map.of("sub", "carol-id", "org", "default");
    }

    @Override
    protected Actor expectedActor() {
        return new Actor("carol-id", "globex", "Carol");
    }

    @Override
    protected Map<String, Object> disabledUserClaims() {
        return Map.of("sub", "gone-id");
    }
}
