package com.addf.backend.armature.identity;

import java.util.Map;
import java.util.Optional;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;

/**
 * Turns an authenticated principal, whoever issued it, into an Armature {@link Actor}.
 *
 * <h2>Pattern</h2>
 * Adapter: the port is the question "who is this, in which organization?"; each identity provider
 * is an adapter that answers it from its own claims.
 *
 * <h2>Principle</h2>
 * Dependency inversion: controllers and the domain depend on this interface and on {@link Actor},
 * never on Spring Security's principal types or on where the token came from.
 *
 * <h2>Why here</h2>
 * Armature issues its own tokens now (ADR-0011), and the plan schedules a second adapter for an
 * enterprise provider such as Microsoft Entra, which maps its {@code oid}, {@code tid}, and
 * {@code roles} claims. Both must pass {@code ActorResolverContract}.
 *
 * <h2>How to extend</h2>
 * Implement this interface as a {@code @SecondaryAdapter} in {@code identity.internal}, switched on
 * by configuration, and extend {@code ActorResolverContract} in its test.
 *
 * <h2>See also</h2>
 * {@code docs/adr/0011-own-oidc-issuer.md}, {@code docs/patterns/adapter.md}.
 */
@SecondaryPort
@DesignPattern(pattern = Pattern.ADAPTER, role = "Target", doc = "docs/patterns/adapter.md")
@SolidPrinciple(value = Principle.DEPENDENCY_INVERSION, note = "Callers never see the provider's principal types.")
public interface ActorResolver {

    /**
     * @param subject the token's or session's {@code sub} claim
     * @param claims every claim the provider sent, for adapters that need more than the subject
     * @return the actor, or empty when the subject is not (or no longer) a known, enabled user
     */
    Optional<Actor> resolve(String subject, Map<String, Object> claims);
}
