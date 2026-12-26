package com.addf.backend.armature.identity;

import java.util.List;
import java.util.function.Supplier;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Runs work as a person, outside the request they signed in with (INC-03b): an agent's tool runs on
 * whatever thread the model's client calls it from, where Spring Security has no authentication, yet the
 * services it calls check every permission against the person ({@code @PreAuthorize}, ADR-0024).
 *
 * <p>The person is named by their user id alone, so {@link ActorResolver} resolves them again, exactly as
 * for a request: a person disabled since the request started is refused. An agent acting for them
 * ({@link Actor#peer()}) is carried along as it was, since its grant came with the request's token.
 */
public final class ActingAs {

    /**
     * Where an MCP request's transport context carries its {@link Actor} (INC-03c): resolved from the
     * request's token on the request's own thread, for tools that run on another.
     */
    public static final String MCP_ACTOR = "armature.actor";

    private ActingAs() {
    }

    /** Runs {@code work} as {@code actor} on this thread, then puts back whatever was there before. */
    public static <T> T actor(Actor actor, Supplier<T> work) {
        SecurityContext previous = SecurityContextHolder.getContext();
        SecurityContext acting = SecurityContextHolder.createEmptyContext();
        UsernamePasswordAuthenticationToken authentication = UsernamePasswordAuthenticationToken.authenticated(
                actor.userId(), null, List.of());
        // An agent acting for the person goes along (SPEC-INC-08), so method security caps them by its grant too.
        authentication.setDetails(actor.peer());
        acting.setAuthentication(authentication);
        SecurityContextHolder.setContext(acting);
        try {
            return work.get();
        } finally {
            SecurityContextHolder.setContext(previous);
        }
    }
}
