package com.addf.backend.armature.identity.internal;

import java.util.Optional;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.CurrentActor;

/** {@link CurrentActor} from Spring Security's context on this thread, resolved as a controller's {@code Actor} is. */
@Component
class SecurityContextCurrentActor implements CurrentActor {

    private final ActorResolver actors;
    private final IdentityStore store;

    SecurityContextCurrentActor(ActorResolver actors, IdentityStore store) {
        this.actors = actors;
        this.store = store;
    }

    @Override
    public Optional<Actor> get() {
        return Principals.actor(SecurityContextHolder.getContext().getAuthentication(), actors);
    }

    @Override
    public Optional<String> organizationOfUser(String userName) {
        if (userName == null || userName.isBlank()) {
            return Optional.empty();
        }
        return store.userByEmail(userName).map(UserAccount::organizationId);
    }
}
