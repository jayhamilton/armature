/**
 * Identity (ADR-0011): who is calling. Armature runs its own OIDC authorization server, signs the
 * browser in through a backend for frontend session, and accepts bearer tokens from that issuer.
 * Other modules see only {@link com.addf.backend.armature.identity.Actor} (a controller method may
 * simply declare an {@code Actor} parameter) and the
 * {@link com.addf.backend.armature.identity.ActorResolver} port; nothing outside {@code internal}
 * knows that the issuer is local.
 */
@ApplicationModule(displayName = "Identity", allowedDependencies = { "patterns", "problem" })
package com.addf.backend.armature.identity;

import org.springframework.modulith.ApplicationModule;
