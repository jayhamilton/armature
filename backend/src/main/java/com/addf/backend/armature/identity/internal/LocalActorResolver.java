package com.addf.backend.armature.identity.internal;

import java.util.Map;
import java.util.Optional;

import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;

/**
 * Resolves actors issued by Armature's own authorization server: the subject is a user id, and the
 * user's organization comes from the identity store, not from the token, so a user moved to another
 * organization is moved at once.
 */
@SecondaryAdapter
@Component
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
class LocalActorResolver implements ActorResolver {

    private final IdentityStore store;

    LocalActorResolver(IdentityStore store) {
        this.store = store;
    }

    @Override
    public Optional<Actor> resolve(String subject, Map<String, Object> claims) {
        return store.userById(subject)
                .filter(UserAccount::enabled)
                .map(user -> new Actor(user.id(), user.organizationId(), user.displayName()));
    }
}
