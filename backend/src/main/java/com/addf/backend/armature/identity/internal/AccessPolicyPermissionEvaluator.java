package com.addf.backend.armature.identity.internal;

import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.security.access.PermissionEvaluator;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import com.addf.backend.armature.identity.AccessPolicy;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.Permission;
import com.addf.backend.armature.identity.ProtectedResource;
import com.addf.backend.armature.identity.ScopedResources;
import com.addf.backend.armature.problem.AuthenticationRequiredException;
import com.addf.backend.armature.problem.NotPermittedException;
import com.addf.backend.armature.problem.ResourceNotFoundException;

/**
 * Answers {@code @PreAuthorize("hasPermission(#id, 'Board', 'board:edit')")} by asking
 * {@link AccessPolicy}, so method security and (from INC-02) HAL links ask the same question of the
 * same code.
 *
 * <p>It never answers "no" with {@code false}, because a refusal should say why:
 * <ul>
 * <li>a resource the actor may not even read is not found, the same as one that does not exist, so
 * its id gives nothing away (SPEC-INC-01c2, decision 3; ADR-0024);</li>
 * <li>a resource the actor may read, but not change this way, is {@code not-permitted}, naming the
 * permission.</li>
 * </ul>
 * The resource is found through the {@link ScopedResources} registered for its type, so a new
 * protected type needs no change here.
 */
@Component
class AccessPolicyPermissionEvaluator implements PermissionEvaluator {

    private final AccessPolicy policy;
    private final ActorResolver actors;
    private final Map<String, ScopedResources> resourcesByType;

    AccessPolicyPermissionEvaluator(AccessPolicy policy, ActorResolver actors, List<ScopedResources> resources) {
        this.policy = policy;
        this.actors = actors;
        this.resourcesByType = resources.stream().collect(Collectors.toMap(ScopedResources::type, Function.identity()));
    }

    @Override
    public boolean hasPermission(Authentication authentication, Serializable id, String type, Object permission) {
        Actor actor = Principals.actor(authentication, actors).orElseThrow(() -> new AuthenticationRequiredException(
                "This request is signed in as someone Armature does not know, or whose account is disabled."));
        ScopedResources resources = resourcesByType.get(type);
        if (resources == null) {
            throw new IllegalArgumentException("No ScopedResources for @type '" + type + "'");
        }
        ProtectedResource resource = resources.find(id.toString())
                .filter(found -> policy.permits(actor, Permission.BOARD_READ, found))
                .orElseThrow(() -> new ResourceNotFoundException(resources.noun(), id.toString()));
        Permission needed = Permission.fromCode(permission.toString());
        if (!policy.permits(actor, needed, resource)) {
            throw NotPermittedException.missing(needed.code(), resources.noun(), id.toString());
        }
        return true;
    }

    /** Not used: every check names a type and an id, which is all the API knows before it loads anything. */
    @Override
    public boolean hasPermission(Authentication authentication, Object target, Object permission) {
        throw new UnsupportedOperationException("Use hasPermission(#id, '<type>', '<permission>')");
    }
}
