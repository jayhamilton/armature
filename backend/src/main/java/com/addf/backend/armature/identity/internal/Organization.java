package com.addf.backend.armature.identity.internal;

/** A tenant: every user and every board belongs to exactly one. */
public record Organization(String id, String name) {

    /** The organization migration V2 creates for boards that existed before identity (INC-01c). */
    public static final Organization DEFAULT = new Organization("default", "Default");
}
