package com.addf.backend.armature.identity.internal;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import com.addf.backend.armature.identity.ActingAs;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.PeerAgent;
import com.addf.backend.armature.identity.ActorResolver;

/**
 * Turns Spring Security's {@link Authentication} into an {@link Actor}. A session's OIDC user and a
 * bearer token's JWT both carry claims with a {@code sub}; anything else (a test's authentication)
 * is named by its subject alone.
 */
final class Principals {

    private Principals() {
    }

    static Optional<Actor> actor(Authentication authentication, ActorResolver actors) {
        if (authentication == null) {
            return Optional.empty();
        }
        Map<String, Object> claims = claims(authentication);
        Object subject = claims.getOrDefault("sub", authentication.getName());
        Optional<PeerAgent> peer = peer(authentication, claims);
        return actors.resolve(subject == null ? null : subject.toString(), claims)
                .map(actor -> peer.map(actor::actingThrough).orElse(actor));
    }

    /**
     * The agent acting for the person (SPEC-INC-08): named by a token's {@code act} claim, which Armature's issuer
     * writes only when a peer exchanged the person's token for one of its own, with the permissions its
     * {@code scope} names; or carried as the details of an authentication {@link ActingAs} made.
     */
    static Optional<PeerAgent> peer(Authentication authentication, Map<String, Object> claims) {
        if (authentication.getDetails() instanceof PeerAgent carried) {
            return Optional.of(carried);
        }
        if (claims.get("act") instanceof Map<?, ?> act && act.get("sub") instanceof String client) {
            return Optional.of(PeerAgent.fromScopes(client, scopes(claims.get("scope"))));
        }
        return Optional.empty();
    }

    /** A {@code scope} claim as a list of scopes: Spring writes a list, other issuers a space separated string. */
    private static List<String> scopes(Object scope) {
        if (scope instanceof Collection<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        if (scope instanceof String text && !text.isBlank()) {
            return List.of(text.trim().split("\\s+"));
        }
        return List.of();
    }

    private static Map<String, Object> claims(Authentication authentication) {
        Object principal = authentication.getPrincipal();
        if (principal instanceof Jwt jwt) {
            return jwt.getClaims();
        }
        if (principal instanceof OAuth2AuthenticatedPrincipal user) {
            return user.getAttributes();
        }
        return Map.of();
    }
}
