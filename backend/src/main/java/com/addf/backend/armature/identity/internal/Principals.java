package com.addf.backend.armature.identity.internal;

import java.util.Map;
import java.util.Optional;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import com.addf.backend.armature.identity.Actor;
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
        return actors.resolve(subject == null ? null : subject.toString(), claims);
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
