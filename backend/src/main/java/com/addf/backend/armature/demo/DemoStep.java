package com.addf.backend.armature.demo;

import java.util.Locale;
import java.util.Optional;

/**
 * Where the demo scenario stands (plan, "Demo services and scenario"): a business customer's fiber
 * fails, the routers fail over to 5G, the data usage spikes, the bill carries an overage, and a credit
 * posts. Each step includes everything before it.
 *
 * <p>This is a script for a demo, not a lifecycle: any step can be set at any time, so it is a plain
 * enum rather than the State pattern the board lifecycle uses.
 */
public enum DemoStep {
    /** Everything is fine. */
    NORMAL,
    /** The fiber is down, an alarm is raised, the routers run on 5G, and usage spikes. */
    OUTAGE,
    /** The fiber is back, the alarm is cleared, the routers return to fiber. */
    RESTORED,
    /** The month's bill is issued, with a 5G overage charge. */
    BILLED,
    /** A credit for the outage posts to the bill. */
    CREDITED;

    /** The step as written in paths, for example {@code outage}. */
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
