package com.addf.backend.armature.capability;

import java.util.List;
import java.util.Set;

import com.addf.backend.armature.lifecycle.LifecycleEngine;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.springframework.stereotype.Service;

/**
 * The capability lifecycle: {@code DISCOVERED} to {@code VALIDATED} to {@code INACTIVE}; an activation event
 * moves it to {@code ACTIVATING} and then {@code ACTIVE} or {@code FAILED}; a failed one can be retried; an
 * administrator can disable it from {@code INACTIVE}, {@code ACTIVE}, or {@code FAILED}, and enable it again
 * (SPEC-INC-06, 06a).
 *
 * <h2>Pattern</h2>
 * State: the Context. It holds no rules of its own; it hands each event to the current state.
 *
 * <h2>Principle</h2>
 * Open/Closed: adding a state or transition never edits this class.
 *
 * <h2>Why here</h2>
 * The capability is the last of the plan's four lifecycles behind {@link LifecycleEngine}.
 *
 * <h2>How to extend</h2>
 * Change {@link CapabilityState} and its records; this class stays as it is.
 *
 * <h2>See also</h2>
 * {@code docs/patterns/state.md}, {@code docs/architecture/state/capability.svg}, {@code CapabilityLifecycleTest}.
 */
@Service
@DesignPattern(pattern = Pattern.STATE, role = "Context", doc = "docs/patterns/state.md")
@SolidPrinciple(value = Principle.OPEN_CLOSED, note = "Delegates every decision to the current state.")
public class CapabilityLifecycle implements LifecycleEngine<CapabilityState, CapabilityEvent> {

    /** Every state, so a stored state name can be turned back into its state. */
    static final List<CapabilityState> STATES = List.of(new CapabilityState.Discovered(),
            new CapabilityState.Validated(), new CapabilityState.Inactive(), new CapabilityState.Activating(),
            new CapabilityState.Active(), new CapabilityState.Failed(), new CapabilityState.Disabled());

    @Override
    public CapabilityState initialState() {
        return new CapabilityState.Discovered();
    }

    @Override
    public Set<CapabilityEvent> allowedEvents(CapabilityState state) {
        return state.allowedEvents();
    }

    @Override
    public CapabilityState fire(CapabilityState state, CapabilityEvent event) {
        return event.applyTo(state);
    }

    /** The state with this name, the inverse of {@link CapabilityState#name()}, for storage adapters. */
    public CapabilityState state(String name) {
        return STATES.stream().filter(state -> state.name().equals(name)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("There is no capability state named '" + name + "'."));
    }
}
