package com.addf.backend.armature.board;

import java.util.List;
import java.util.Set;

import com.addf.backend.armature.lifecycle.LifecycleEngine;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.springframework.stereotype.Service;

/**
 * The board composition lifecycle: {@code PROPOSED} to {@code APPLIED} or {@code REJECTED}, and
 * {@code APPLIED} to {@code UNDONE} (SPEC-INC-03, 03a).
 *
 * <h2>Pattern</h2>
 * State: the Context. It holds no rules of its own; it hands each event to the current state.
 *
 * <h2>Principle</h2>
 * Open/Closed: adding a state or transition never edits this class.
 *
 * <h2>Why here</h2>
 * The composition task resource is the second of the plan's four lifecycles behind
 * {@link LifecycleEngine}, so the port now has two implementations.
 *
 * <h2>How to extend</h2>
 * Change {@link CompositionState} and its records; this class stays as it is.
 *
 * <h2>See also</h2>
 * {@code docs/patterns/state.md}, {@link BoardLifecycle}, {@code BoardCompositionLifecycleTest}.
 */
@Service
@DesignPattern(pattern = Pattern.STATE, role = "Context", doc = "docs/patterns/state.md")
@SolidPrinciple(value = Principle.OPEN_CLOSED, note = "Delegates every decision to the current state.")
public class BoardCompositionLifecycle implements LifecycleEngine<CompositionState, CompositionEvent> {

    /** Every composition state, so a stored state name can be turned back into its state. */
    static final List<CompositionState> STATES = List.of(new CompositionState.Proposed(),
            new CompositionState.Applied(), new CompositionState.Rejected(), new CompositionState.Undone());

    @Override
    public CompositionState initialState() {
        return new CompositionState.Proposed();
    }

    @Override
    public Set<CompositionEvent> allowedEvents(CompositionState state) {
        return state.allowedEvents();
    }

    @Override
    public CompositionState fire(CompositionState state, CompositionEvent event) {
        return event.applyTo(state);
    }

    /** The state with this name, the inverse of {@link CompositionState#name()}, for storage adapters. */
    public CompositionState state(String name) {
        return STATES.stream().filter(state -> state.name().equals(name)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("There is no composition state named '" + name + "'."));
    }
}
