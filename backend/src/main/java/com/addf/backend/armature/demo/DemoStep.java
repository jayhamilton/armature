package com.addf.backend.armature.demo;

import java.util.Locale;
import java.util.Optional;

/**
 * Where the demo scenario stands (plan, "Demo services and scenario"): an online store's sale brings far more visitors
 * than usual, the site slows down, scaling adds servers, the bill carries them, and a credit posts. Each step includes
 * everything before it.
 *
 * <p>This is a script for a demo, not a lifecycle: any step can be set at any time, so it is a plain
 * enum rather than the State pattern the board lifecycle uses.
 */
public enum DemoStep {
    /** Everything is fine. */
    NORMAL,
    /** The sale is on: visitors spike, the site is slow, an incident is open, and scaling has added two servers. */
    SLOWDOWN,
    /** The site is fast again, the incident is resolved, and the added servers are removed. */
    RECOVERED,
    /** The month's bill is issued, with a charge for the extra servers. */
    BILLED,
    /** A credit for the slowdown posts to the bill. */
    CREDITED;

    /** The step as written in paths, for example {@code slowdown}. */
    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Whether the scenario has reached {@code step}. */
    boolean reached(DemoStep step) {
        return compareTo(step) >= 0;
    }

    static Optional<DemoStep> fromValue(String value) {
        for (DemoStep step : values()) {
            if (step.value().equals(value)) {
                return Optional.of(step);
            }
        }
        return Optional.empty();
    }
}
