package com.addf.backend.armature.capability;

import java.util.Locale;
import java.util.function.UnaryOperator;

/**
 * The events a capability's lifecycle understands. Each carries the {@link CapabilityState} operation it
 * triggers, so firing one needs no {@code switch}: the current state decides. {@link #ACTIVATE},
 * {@link #RETRY}, {@link #DISABLE}, and {@link #ENABLE} are offered to administrators as links; the registry
 * fires the others.
 */
public enum CapabilityEvent {
    VALIDATE(CapabilityState::validate),
    INSTALL(CapabilityState::install),
    ACTIVATE(CapabilityState::activate),
    SUCCEED(CapabilityState::succeed),
    FAIL(CapabilityState::fail),
    RETRY(CapabilityState::retry),
    DISABLE(CapabilityState::disable),
    ENABLE(CapabilityState::enable);

    private final UnaryOperator<CapabilityState> operation;

    CapabilityEvent(UnaryOperator<CapabilityState> operation) {
        this.operation = operation;
    }

    /** The event's name in diagrams, addresses, and link relations: {@code activate}, {@code retry}. */
    public String pathName() {
        return name().toLowerCase(Locale.ROOT);
    }

    CapabilityState applyTo(CapabilityState state) {
        return operation.apply(state);
    }
}
