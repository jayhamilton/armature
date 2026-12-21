package com.addf.backend.armature.datasource;

import java.util.Locale;

/**
 * How a data source tells Armature its data changed (ADR-0009): it pushes a notice, the server polls
 * it, or it never changes while a board is open.
 */
public enum UpdateMode {
    /** The source reports changes itself ({@link ExternalDataChanged}). */
    PUSH,
    /** The server fetches it every {@code pollSeconds} while someone watches its board. */
    POLL,
    /** The data is read when the gadget opens and not again. */
    NONE;

    /** The value as written in a data source, for example {@code push}. */
    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Reads a data source's {@code updateMode}; missing means {@link #NONE}. */
    static UpdateMode parse(String text) {
        if (text == null || text.isBlank()) {
            return NONE;
        }
        for (UpdateMode mode : values()) {
            if (mode.value().equals(text)) {
                return mode;
            }
        }
        throw new DataSourceInvalidException("updateMode is '" + text + "'; use push, poll, or none.", "/updateMode");
    }
}
