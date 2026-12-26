package com.addf.backend.armature.identity;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import org.springframework.stereotype.Service;

import com.addf.backend.armature.identity.AccessRule.AllOf;
import com.addf.backend.armature.identity.AccessRule.AnyOf;
import com.addf.backend.armature.identity.AccessRule.OwnerRule;
import com.addf.backend.armature.identity.AccessRule.PeerGrantRule;
import com.addf.backend.armature.identity.AccessRule.RoleAtScopeRule;
import com.addf.backend.armature.identity.AccessRule.TenantRule;
import com.addf.backend.armature.identity.internal.RoleAssignmentStore;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;

/**
 * May this actor do this on this resource? The one place Armature answers that question.
 *
 * <h2>Pattern</h2>
 * Specification: the policy is a tree of {@link AccessRule}s, evaluated against each request. Read
 * {@link #RULES} as the policy itself.
 *
 * <h2>Principle</h2>
 * Single responsibility: it decides, and nothing else. Where roles came from is
 * {@link ActorResolver}'s business, how a refusal looks is the problem module's, and which
 * operation needs which permission is declared where the operation is.
 *
 * <h2>Why here</h2>
 * Method security on the board resources asks it now; HAL links (INC-02) and agents' tool lists
 * (INC-03, INC-07) will ask the same code, so a link can never offer what the API refuses. It is a
 * class, not a port: the plan says it stays unchanged when the identity provider changes.
 *
 * <h2>How to extend</h2>
 * Add an {@link AccessRule} and place it in {@link #RULES}. {@code AuthorizationMatrixTest} checks
 * every role, permission, and scope and regenerates {@code docs/security/permissions.md}.
 *
 * <h2>See also</h2>
 * {@code docs/security/README.md}, {@code docs/security/permissions.md}, ADR-0022, ADR-0024.
 */
@Service
@DesignPattern(pattern = Pattern.INTERPRETER_SPECIFICATION, role = "Client",
        doc = "docs/patterns/interpreter-specification.md")
@SolidPrinciple(value = Principle.SINGLE_RESPONSIBILITY, note = "Decides access; does not resolve roles or write refusals.")
public class AccessPolicy {

    /**
     * Inside the actor's organization, the resource's owner, a role on the resource, or a role in
     * the organization grants; a platform role grants anywhere (the Platform Admin exception to the
     * tenant rule, SPEC-INC-01c B2). An agent acting for the person must also have been granted the
     * permission (SPEC-INC-08).
     */
    static final AccessRule RULES = new AllOf(List.of(
            new PeerGrantRule(),
            new AnyOf(List.of(
                    new AllOf(List.of(
                            new TenantRule(),
                            new AnyOf(List.of(
                                    new OwnerRule(),
                                    new RoleAtScopeRule(Scope.BOARD),
                                    new RoleAtScopeRule(Scope.ORGANIZATION))))),
                    new RoleAtScopeRule(Scope.PLATFORM)))));

    private final RoleAssignmentStore assignments;

    public AccessPolicy(RoleAssignmentStore assignments) {
        this.assignments = assignments;
    }

    public boolean permits(Actor actor, Permission permission, ProtectedResource resource) {
        Supplier<Set<Role>> boardRoles = memoized(
                () -> assignments.rolesOn(actor.userId(), Scope.BOARD, resource.id()));
        return RULES.grants(new AccessRule.Request(actor, permission, resource, boardRoles));
    }

    /**
     * Whether the agent acting for the actor, if any, was granted this permission: for a step that names no
     * resource yet, such as proposing a new board. A person acting themselves always passes.
     */
    public boolean peerGrants(Actor actor, Permission permission) {
        return new PeerGrantRule().grants(new AccessRule.Request(actor, permission, null, Set::of));
    }

    private static <T> Supplier<T> memoized(Supplier<T> supplier) {
        return new Supplier<>() {
            private T value;

            @Override
            public T get() {
                if (value == null) {
                    value = supplier.get();
                }
                return value;
            }
        };
    }
}
