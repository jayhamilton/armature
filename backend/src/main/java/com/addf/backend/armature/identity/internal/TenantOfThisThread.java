package com.addf.backend.armature.identity.internal;

import java.util.Optional;
import java.util.function.Supplier;

import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.Role;
import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Which organization's rows the work on this thread may see (SPEC-INC-10, 10b, decision 4):
 * <ul>
 *   <li>a person is signed in on this thread (a request, or work {@code ActingAs} them): their organization, or
 *       {@value #EVERY} for a Platform Admin;</li>
 *   <li>a request through Armature's security filters with nobody known signed in: none ({@code ""}), so it fails
 *       closed;</li>
 *   <li>anything else (scheduled jobs, listeners after commit, startup): {@value #EVERY}, the system.</li>
 * </ul>
 * Finding the person reads the identity tables, which have no policies; that read is given no organization.
 */
final class TenantOfThisThread implements Supplier<String> {

    static final String EVERY = "*";

    static final String NONE = "";

    private static final ThreadLocal<Boolean> RESOLVING = ThreadLocal.withInitial(() -> false);

    /** Set while this thread serves a request that came through Armature's security filters. */
    private static final ThreadLocal<InRequest> REQUEST = new ThreadLocal<>();

    private final ObjectProvider<ActorResolver> actors;

    TenantOfThisThread(ObjectProvider<ActorResolver> actors) {
        this.actors = actors;
    }

    @Override
    public String get() {
        if (RESOLVING.get()) {
            return NONE;
        }
        InRequest request = REQUEST.get();
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean person = authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
        if (!person) {
            return request == null ? EVERY : NONE;
        }
        if (request != null && request.authentication == authentication) {
            return request.tenant;
        }
        String tenant = resolve(authentication).map(TenantOfThisThread::tenantOf).orElse(NONE);
        if (request != null) {
            request.authentication = authentication;
            request.tenant = tenant;
        }
        return tenant;
    }

    private Optional<Actor> resolve(Authentication authentication) {
        RESOLVING.set(true);
        try {
            return Principals.actor(authentication, actors.getObject());
        } finally {
            RESOLVING.remove();
        }
    }

    private static String tenantOf(Actor actor) {
        return actor.roles().contains(Role.PLATFORM_ADMIN) ? EVERY : actor.organizationId();
    }

    /**
     * A filter in Armature's security chain: marks this thread as serving a request until the request ends, so a
     * request with nobody signed in sees no organization rather than every one.
     */
    static void markRequest(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        InRequest outer = REQUEST.get();
        REQUEST.set(new InRequest());
        try {
            chain.doFilter(request, response);
        } finally {
            if (outer == null) {
                REQUEST.remove();
            } else {
                REQUEST.set(outer);
            }
        }
    }

    /** This request's resolved tenant, kept for the authentication it was resolved for. */
    private static final class InRequest {
        private Authentication authentication;
        private String tenant;
    }
}
