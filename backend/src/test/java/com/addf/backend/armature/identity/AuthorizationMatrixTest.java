package com.addf.backend.armature.identity;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.addf.backend.armature.identity.internal.InMemoryIdentityStore;
import com.addf.backend.armature.identity.internal.InMemoryRoleAssignmentStore;
import com.addf.backend.armature.identity.internal.RoleAssignment;
import com.addf.backend.armature.identity.internal.UserAccount;

/**
 * The authorization matrix (plan, "Guardrails" under authentication and authorization). Every role,
 * at its own scope, against every permission, in its own organization and in another one, through
 * {@link AccessPolicy} itself. It writes {@code docs/security/permissions.md} and fails when the
 * committed file is stale (run with {@code -Dpermissions.write=true} to rewrite it). Lifecycle
 * states join the table in INC-02.
 */
class AuthorizationMatrixTest {

    private static final Path PERMISSIONS = Path.of("..").toAbsolutePath().normalize()
            .resolve("docs/security/permissions.md");

    private final InMemoryIdentityStore users = new InMemoryIdentityStore();
    private final InMemoryRoleAssignmentStore assignments = new InMemoryRoleAssignmentStore(users);
    private final AccessPolicy policy = new AccessPolicy(assignments);

    /** The ways an actor can stand towards one board in the Default organization. */
    private enum Standing {
        OWNER_BY_OWNERSHIP("The board's owner (by ownership)", null),
        VIEWER("Viewer on the board", Role.VIEWER),
        EDITOR("Editor on the board", Role.EDITOR),
        OWNER("Owner on the board (by assignment)", Role.OWNER),
        ORG_ADMIN("Org Admin", Role.ORG_ADMIN),
        SUPPORT_AGENT("Support Agent", Role.SUPPORT_AGENT),
        CAPABILITY_ADMIN("Capability Admin", Role.CAPABILITY_ADMIN),
        PLATFORM_ADMIN("Platform Admin", Role.PLATFORM_ADMIN),
        MEMBER("A member with no role", null);

        final String label;
        final Role role;

        Standing(String label, Role role) {
            this.label = label;
            this.role = role;
        }
    }

    /** What each standing may do in its own organization: exactly its role's permissions. */
    private static Set<Permission> expectedAtHome(Standing standing) {
        if (standing == Standing.OWNER_BY_OWNERSHIP) {
            return Role.OWNER.permissions();
        }
        return standing.role == null ? Set.of() : standing.role.permissions();
    }

    /**
     * In another organization only platform roles count: Platform Admin reaches everything (SPEC-INC-01c
     * B2), and Capability Admin keeps its one permission, which concerns no board (ADR-0022).
     */
    private static Set<Permission> expectedAbroad(Standing standing) {
        return standing.role != null && standing.role.scope() == Scope.PLATFORM ? standing.role.permissions() : Set.of();
    }

    @Test
    void everyStandingHoldsExactlyItsPermissionsAtHomeAndOnlyPlatformRolesCountAbroad() {
        for (Standing standing : Standing.values()) {
            assertThat(granted(standing, "default")).as("%s in its own organization", standing.label)
                    .isEqualTo(expectedAtHome(standing));
            assertThat(granted(standing, "globex")).as("%s in another organization", standing.label)
                    .isEqualTo(expectedAbroad(standing));
        }
    }

    @Test
    void theCommittedMatrixIsCurrent() throws IOException {
        String generated = matrix();
        if (Boolean.getBoolean("permissions.write")) {
            Files.writeString(PERMISSIONS, generated);
            return;
        }
        assertThat(Files.readString(PERMISSIONS))
                .as("docs/security/permissions.md is out of date; regenerate it with "
                        + "./mvnw test -Dtest=AuthorizationMatrixTest -Dpermissions.write=true")
                .isEqualTo(generated);
    }

    /** The permissions the standing's actor holds on a board in the Default organization. */
    private Set<Permission> granted(Standing standing, String actorOrganization) {
        String userId = "user-" + standing.name() + "-" + actorOrganization;
        if (users.userById(userId).isEmpty()) {
            users.save(new UserAccount(userId, "default", userId + "@example.com", standing.label, "{noop}x", true));
        }
        String boardId = "board-of-" + userId;
        Set<Role> actorRoles = Set.of();
        if (standing.role != null && standing.role.scope() == Scope.BOARD) {
            assignments.assign(new RoleAssignment(userId, standing.role, boardId));
        } else if (standing.role != null) {
            actorRoles = Set.of(standing.role);
        }
        Actor actor = new Actor(userId, actorOrganization, standing.label, actorRoles);
        String owner = standing == Standing.OWNER_BY_OWNERSHIP ? userId : "someone-else";
        ProtectedResource board = new ProtectedResource("Board", boardId, "default", owner, "DRAFT");
        return Arrays.stream(Permission.values()).filter(permission -> policy.permits(actor, permission, board))
                .collect(Collectors.toSet());
    }

    private String matrix() {
        List<String> lines = new ArrayList<>();
        lines.add("# Permissions matrix");
        lines.add("");
        lines.add("Generated by `AuthorizationMatrixTest` from `AccessPolicy` itself; do not edit by hand. Run");
        lines.add("`./mvnw test -Dtest=AuthorizationMatrixTest -Dpermissions.write=true` in `backend` to regenerate it.");
        lines.add("");
        lines.add("## Roles");
        lines.add("");
        lines.add("| Role | Id | Scope | " + Arrays.stream(Permission.values()).map(p -> "`" + p.code() + "`")
                .collect(Collectors.joining(" | ")) + " |");
        lines.add("| --- | --- | --- | " + Arrays.stream(Permission.values()).map(p -> "---")
                .collect(Collectors.joining(" | ")) + " |");
        for (Role role : Role.values()) {
            lines.add("| " + role.displayName() + " | `" + role.id() + "` | " + role.scope().name().toLowerCase() + " | "
                    + Arrays.stream(Permission.values()).map(p -> role.grants(p) ? "yes" : "")
                            .collect(Collectors.joining(" | ")) + " |");
        }
        lines.add("");
        lines.add("## Who may do what to one board");
        lines.add("");
        lines.add("Each row asks `AccessPolicy` about a board in the actor's own organization, and about the same");
        lines.add("board from another organization. A board the actor may not read answers `404`; one it may read");
        lines.add("but not change this way answers `403 not-permitted` (ADR-0024).");
        lines.add("");
        lines.add("| Actor | In its own organization | From another organization |");
        lines.add("| --- | --- | --- |");
        for (Standing standing : Standing.values()) {
            lines.add("| " + standing.label + " | " + codes(granted(standing, "default")) + " | "
                    + codes(granted(standing, "globex")) + " |");
        }
        lines.add("");
        return String.join("\n", lines);
    }

    private static String codes(Set<Permission> permissions) {
        if (permissions.isEmpty()) {
            return "nothing";
        }
        if (permissions.size() == Permission.values().length) {
            return "everything";
        }
        return Arrays.stream(Permission.values()).filter(permissions::contains).map(p -> "`" + p.code() + "`")
                .collect(Collectors.joining(", "));
    }
}
