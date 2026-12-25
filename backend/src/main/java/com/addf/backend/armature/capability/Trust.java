package com.addf.backend.armature.capability;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * How far a capability's MCP Apps and tools are trusted (SPEC-INC-07, decision 3; ADR-0026), declared in the
 * manifest's {@code trust} and so chosen by the administrator who registers it. Each level allows what the one
 * before it allows, and more.
 */
public enum Trust {

    /** The default: an app view may only draw its tool result; the assistant gets the read only tools. */
    UNTRUSTED,

    /** A view may also call its own server's read only tools, and reach the origins it and the manifest allow. */
    LIMITED,

    /** A view and the assistant may also call tools that change things, and a view may open links. */
    TRUSTED;

    /** The level as the manifest writes it. */
    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Whether this level allows at least what {@code other} allows. */
    public boolean atLeast(Trust other) {
        return compareTo(other) >= 0;
    }

    public static Optional<Trust> parse(String value) {
        return value == null ? Optional.empty()
                : Arrays.stream(values()).filter(level -> level.value().equals(value)).findFirst();
    }
}
