package com.addf.backend.armature.answer;

import java.util.List;
import java.util.Set;

import com.addf.backend.armature.lifecycle.LifecycleEngine;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.springframework.stereotype.Service;

/**
 * The pinned answer lifecycle: {@code FRESH} to {@code STALE} when its data may have changed, any of
 * {@code FRESH}, {@code STALE}, or {@code FAILED} to {@code REFRESHING}, and {@code REFRESHING} to
 * {@code FRESH} or {@code FAILED} (SPEC-INC-05, 05b).
 *
 * <h2>Pattern</h2>
 * State: the Context. It holds no rules of its own; it hands each event to the current state.
 *
 * <h2>Principle</h2>
 * Open/Closed: adding a state or transition never edits this class.
 *
 * <h2>Why here</h2>
 * The pinned answer is the third of the plan's four lifecycles behind {@link LifecycleEngine}.
 *
 * <h2>How to extend</h2>
 * Change {@link PinnedAnswerState} and its records; this class stays as it is.
 *
 * <h2>See also</h2>
 * {@code docs/patterns/state.md}, {@code docs/architecture/state/pinned-answer.svg},
 * {@code PinnedAnswerLifecycleTest}.
 */
@Service
@DesignPattern(pattern = Pattern.STATE, role = "Context", doc = "docs/patterns/state.md")
@SolidPrinciple(value = Principle.OPEN_CLOSED, note = "Delegates every decision to the current state.")
public class PinnedAnswerLifecycle implements LifecycleEngine<PinnedAnswerState, PinnedAnswerEvent> {

    /** Every state, so a stored state name can be turned back into its state. */
    static final List<PinnedAnswerState> STATES = List.of(new PinnedAnswerState.Fresh(), new PinnedAnswerState.Stale(),
            new PinnedAnswerState.Refreshing(), new PinnedAnswerState.Failed());

    @Override
    public PinnedAnswerState initialState() {
        return new PinnedAnswerState.Fresh();
    }

    @Override
    public Set<PinnedAnswerEvent> allowedEvents(PinnedAnswerState state) {
        return state.allowedEvents();
    }

    @Override
    public PinnedAnswerState fire(PinnedAnswerState state, PinnedAnswerEvent event) {
        return event.applyTo(state);
    }

    /** The state with this name, the inverse of {@link PinnedAnswerState#name()}, for storage adapters. */
    public PinnedAnswerState state(String name) {
        return STATES.stream().filter(state -> state.name().equals(name)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("There is no pinned answer state named '" + name + "'."));
    }
}
