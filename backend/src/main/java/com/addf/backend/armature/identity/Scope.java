package com.addf.backend.armature.identity;

/** Where a role applies: one board, every board in one organization, or the whole platform. */
public enum Scope {
    BOARD, ORGANIZATION, PLATFORM;

    /** The scope id of a platform assignment, which has no resource of its own. */
    public static final String PLATFORM_ID = "platform";
}
