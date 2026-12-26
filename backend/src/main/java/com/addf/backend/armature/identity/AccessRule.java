package com.addf.backend.armature.identity;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;

/**
 * One rule of {@link AccessPolicy}: given who asks, for which permission, on which resource, it
 * either grants or does not. The policy is a tree of these rules.
 *
 * <h2>Pattern</h2>
 * Specification, a second time. {@code tmf.Specification} decides whether a resource matches a
 * filter; this decides whether a request may go ahead. Leaf rules ({@link TenantRule},
 * {@link OwnerRule}, {@link RoleAtScopeRule}) each check one thing, and {@link AllOf} and
 * {@link AnyOf} combine them, so the policy reads as a sentence.
 *
 * <h2>Principle</h2>
 * Open/Closed: a new rule (INC-02's "nothing but read while ARCHIVED") is a new record added to
 * {@code permits} and to the tree in {@link AccessPolicy}; no existing rule changes.
 *
 * <h2>Why here</h2>
 * Access is the plan's prime example of a decision that must be made in exactly one place: HAL
 * links (INC-02), method security, and agents' tool lists (INC-03, INC-07) all ask it. Small named
 * rules keep that one place readable, and the matrix test exercises each of them.
 *
 * <h2>How to extend</h2>
 * Add a record implementing this interface, add it to {@code permits}, and place it in the tree in
 * {@link AccessPolicy}. {@code AuthorizationMatrixTest} regenerates {@code docs/security/permissions.md}.
 * The identity module may not depend on {@code tmf}, and that specification evaluates JSON, so this
 * is its own small interface rather than a reuse.
 *
 * <h2>See also</h2>
 * {@code docs/patterns/interpreter-specification.md}, {@code docs/security/README.md}.
 */
@DesignPattern(pattern = Pattern.INTERPRETER_SPECIFICATION, role = "Specification",
        doc = "docs/patterns/interpreter-specification.md")
@SolidPrinciple(value = Principle.OPEN_CLOSED, note = "A new access rule is a new record; existing rules do not change.")
sealed interface AccessRule permits AccessRule.AllOf, AccessRule.AnyOf, AccessRule.TenantRule, AccessRule.OwnerRule,
        AccessRule.RoleAtScopeRule, AccessRule.PeerGrantRule {

    boolean grants(Request request);

    /**
     * One question to the policy. Board scope roles are looked up only if a rule needs them, and at
     * most once.
     */
    record Request(Actor actor, Permission permission, ProtectedResource resource, Supplier<Set<Role>> boardRoles) {
    }

    /** Every rule grants. */
    record AllOf(List<AccessRule> rules) implements AccessRule {
        @Override
        public boolean grants(Request request) {
            return rules.stream().allMatch(rule -> rule.grants(request));
        }
    }

    /** At least one rule grants. */
    record AnyOf(List<AccessRule> rules) implements AccessRule {
        @Override
        public boolean grants(Request request) {
            return rules.stream().anyMatch(rule -> rule.grants(request));
        }
    }

    /** The resource is in the actor's own organization (ADR-0022). */
    record TenantRule() implements AccessRule {
        @Override
        public boolean grants(Request request) {
            return request.resource().organizationId().equals(request.actor().organizationId());
        }
    }

    /** The actor owns the resource, and the Owner role grants the permission (SPEC-INC-01c2, decision 2). */
    record OwnerRule() implements AccessRule {
        @Override
        public boolean grants(Request request) {
            return request.resource().ownedBy(request.actor().userId()) && Role.OWNER.grants(request.permission());
        }
    }

    /** A role the actor holds at this scope grants the permission. */
    record RoleAtScopeRule(Scope scope) implements AccessRule {
        @Override
        public boolean grants(Request request) {
            Set<Role> roles = scope == Scope.BOARD ? request.boardRoles().get() : request.actor().roles();
            return roles.stream().filter(role -> role.scope() == scope).anyMatch(role -> role.grants(request.permission()));
        }
    }

    /**
     * When an agent acts for the person (SPEC-INC-08), the agent must have been granted the permission too: a peer
     * never does more than the person, nor more than its token allows.
     */
    record PeerGrantRule() implements AccessRule {
        @Override
        public boolean grants(Request request) {
            PeerAgent peer = request.actor().peer();
            return peer == null || peer.grants(request.permission());
        }
    }
}
