/**
 * Identity (ADR-0011): who is calling, and what they may do. Armature runs its own OIDC
 * authorization server, signs the browser in through a backend for frontend session, and accepts
 * bearer tokens from that issuer.
 * Other modules see only {@link com.addf.backend.armature.identity.Actor} (a controller method may
 * simply declare an {@code Actor} parameter) and the
 * {@link com.addf.backend.armature.identity.ActorResolver} port; nothing outside {@code internal}
 * knows that the issuer is local.
 *
 * <p>Authorization (INC-01c2): {@link com.addf.backend.armature.identity.Role}s bundle
 * {@link com.addf.backend.armature.identity.Permission}s at a {@link com.addf.backend.armature.identity.Scope},
 * and {@link com.addf.backend.armature.identity.AccessPolicy} decides. Modules that own protected
 * resources implement {@link com.addf.backend.armature.identity.ScopedResources} so method security can
 * find them.
 */
@ApplicationModule(displayName = "Identity", allowedDependencies = { "patterns", "problem" })
package com.addf.backend.armature.identity;

import org.springframework.modulith.ApplicationModule;
