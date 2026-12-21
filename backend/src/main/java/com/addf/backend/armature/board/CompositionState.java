package com.addf.backend.armature.board;

import java.util.Set;

import com.addf.backend.armature.lifecycle.TransitionNotAllowedException;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;

/**
 * A board composition's lifecycle state: {@code PROPOSED}, {@code APPLIED}, {@code REJECTED}, or
 * {@code UNDONE} (SPEC-INC-03, 03a).
 *
 * <h2>Pattern</h2>
 * State. This interface is the State role and each nested record a ConcreteState. Every operation is
 * refused by default; a state overrides only the transitions it allows.
 *
 * <h2>Principle</h2>
 * Open/Closed: a new state is a new record; the others do not change. The hierarchy is sealed, so the
 * compiler knows every state.
 *
 * <h2>Why here</h2>
 * The second lifecycle behind {@code LifecycleEngine}, after the board's. It decides which of
 * {@code arm:apply}, {@code arm:reject}, and {@code arm:undo} a composition offers.
 *
 * <h2>How to extend</h2>
 * Add a record to {@code permits} and to {@code BoardCompositionLifecycle.STATES}, override the
 * operations it allows, and list them in {@link #allowedEvents()}. {@code BoardCompositionLifecycleTest}
 * checks that the two agree.
 *
 * <h2>See also</h2>
 * {@link BoardCompositionLifecycle}, {@link CompositionEvent}, {@code docs/patterns/state.md}.
 */
@DesignPattern(pattern = Pattern.STATE, role = "State", doc = "docs/patterns/state.md")
@SolidPrinciple(value = Principle.OPEN_CLOSED, note = "A new composition state is a new record.")
public sealed interface CompositionState permits CompositionState.Proposed, CompositionState.Applied,
        CompositionState.Rejected, CompositionState.Undone {

    /** The state's name as it appears in resources, for example {@code PROPOSED}. */
    String name();

    /** The events this state accepts. Must match the operations the state overrides. */
    Set<CompositionEvent> allowedEvents();

    default CompositionState apply() {
        throw refuse(CompositionEvent.APPLY);
    }

    default CompositionState reject() {
        throw refuse(CompositionEvent.REJECT);
    }

    default CompositionState undo() {
        throw refuse(CompositionEvent.UNDO);
    }

    private TransitionNotAllowedException refuse(CompositionEvent event) {
        return new TransitionNotAllowedException(name(), event.name());
    }

    /** Waiting for a person to look at the diff: it can be applied or rejected. */
    record Proposed() implements CompositionState {
        @Override
        public String name() {
            return "PROPOSED";
        }

        @Override
        public Set<CompositionEvent> allowedEvents() {
            return Set.of(CompositionEvent.APPLY, CompositionEvent.REJECT);
        }

        @Override
        public CompositionState apply() {
            return new Applied();
        }

        @Override
        public CompositionState reject() {
            return new Rejected();
        }
    }

    /** On the board: it can be undone while nobody has changed the board since. */
    record Applied() implements CompositionState {
        @Override
        public String name() {
            return "APPLIED";
        }

        @Override
        public Set<CompositionEvent> allowedEvents() {
            return Set.of(CompositionEvent.UNDO);
        }

        @Override
        public CompositionState undo() {
            return new Undone();
        }
    }

    /** Turned down; the board never changed. Final. */
    record Rejected() implements CompositionState {
        @Override
        public String name() {
            return "REJECTED";
        }

        @Override
        public Set<CompositionEvent> allowedEvents() {
            return Set.of();
        }
    }

    /** Applied, then taken back. Final. */
    record Undone() implements CompositionState {
        @Override
        public String name() {
            return "UNDONE";
        }

        @Override
        public Set<CompositionEvent> allowedEvents() {
            return Set.of();
        }
    }
}
