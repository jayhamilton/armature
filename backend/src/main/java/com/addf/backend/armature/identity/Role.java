package com.addf.backend.armature.identity;

import static com.addf.backend.armature.identity.Permission.AGENT_COMPOSE;
import static com.addf.backend.armature.identity.Permission.ANSWER_PIN;
import static com.addf.backend.armature.identity.Permission.AUDIT_READ;
import static com.addf.backend.armature.identity.Permission.BOARD_ARCHIVE;
import static com.addf.backend.armature.identity.Permission.BOARD_EDIT;
import static com.addf.backend.armature.identity.Permission.BOARD_LOCK;
import static com.addf.backend.armature.identity.Permission.BOARD_PUBLISH;
import static com.addf.backend.armature.identity.Permission.BOARD_READ;
import static com.addf.backend.armature.identity.Permission.BOARD_SHARE;
import static com.addf.backend.armature.identity.Permission.CAPABILITY_MANAGE;
import static com.addf.backend.armature.identity.Permission.HUB_SUBSCRIBE;
import static com.addf.backend.armature.identity.Permission.ORG_MANAGE;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

/**
 * The roles the plan names: bundles of {@link Permission}s, each assigned at one {@link Scope}. This
 * enum is the one definition both stores use; migration V3 seeds the same rows, and
 * {@code RoleCatalogTest} fails if the two drift apart.
 */
public enum Role {

    VIEWER("board-viewer", "Viewer", Scope.BOARD, EnumSet.of(BOARD_READ)),
    EDITOR("board-editor", "Editor", Scope.BOARD, EnumSet.of(BOARD_READ, BOARD_EDIT, AGENT_COMPOSE, ANSWER_PIN)),
    OWNER("board-owner", "Owner", Scope.BOARD, EnumSet.of(BOARD_READ, BOARD_EDIT, BOARD_PUBLISH, BOARD_LOCK,
            BOARD_SHARE, BOARD_ARCHIVE, AGENT_COMPOSE, ANSWER_PIN)),
    ORG_ADMIN("org-admin", "Org Admin", Scope.ORGANIZATION, EnumSet.of(BOARD_READ, BOARD_EDIT, BOARD_PUBLISH,
            BOARD_LOCK, BOARD_SHARE, BOARD_ARCHIVE, ORG_MANAGE, AUDIT_READ, HUB_SUBSCRIBE)),
    SUPPORT_AGENT("support-agent", "Support Agent", Scope.ORGANIZATION, EnumSet.of(BOARD_READ, AUDIT_READ)),
    CAPABILITY_ADMIN("capability-admin", "Capability Admin", Scope.PLATFORM, EnumSet.of(CAPABILITY_MANAGE)),
    PLATFORM_ADMIN("platform-admin", "Platform Admin", Scope.PLATFORM, EnumSet.allOf(Permission.class));

    private final String id;
    private final String displayName;
    private final Scope scope;
    private final Set<Permission> permissions;

    Role(String id, String displayName, Scope scope, Set<Permission> permissions) {
        this.id = id;
        this.displayName = displayName;
        this.scope = scope;
        this.permissions = Set.copyOf(permissions);
    }

    /** The id in the database and, from INC-01c3, in {@code /role/{id}}. */
    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public Scope scope() {
        return scope;
    }

    public Set<Permission> permissions() {
        return permissions;
    }

    public boolean grants(Permission permission) {
        return permissions.contains(permission);
    }

    public static Role fromId(String id) {
        return Arrays.stream(values()).filter(role -> role.id.equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No role '" + id + "'"));
    }
}
