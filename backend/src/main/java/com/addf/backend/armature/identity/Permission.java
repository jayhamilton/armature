package com.addf.backend.armature.identity;

import java.util.Arrays;

/**
 * What an actor may do, as the plan lists it. Roles bundle permissions; {@link AccessPolicy}
 * answers whether an actor holds one on a resource. Migration V3 seeds the same codes, and
 * {@code RoleCatalogTest} keeps the two equal.
 */
public enum Permission {

    BOARD_READ("board:read"),
    BOARD_EDIT("board:edit"),
    BOARD_PUBLISH("board:publish"),
    BOARD_LOCK("board:lock"),
    BOARD_SHARE("board:share"),
    BOARD_ARCHIVE("board:archive"),
    AGENT_COMPOSE("agent:compose"),
    ANSWER_PIN("answer:pin"),
    CAPABILITY_MANAGE("capability:manage"),
    ORG_MANAGE("org:manage"),
    AUDIT_READ("audit:read"),
    /** Subscribing at {@code /hub} sends an organization's events to another system (SPEC-INC-10, 10c). */
    HUB_SUBSCRIBE("hub:subscribe");

    private final String code;

    Permission(String code) {
        this.code = code;
    }

    /** The code used in the database, in {@code hasPermission(...)} expressions, and in problems. */
    public String code() {
        return code;
    }

    public static Permission fromCode(String code) {
        return Arrays.stream(values()).filter(permission -> permission.code.equals(code)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No permission '" + code + "'"));
    }
}
