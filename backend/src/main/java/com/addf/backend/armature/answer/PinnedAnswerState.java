package com.addf.backend.armature.answer;

import java.util.Set;

import com.addf.backend.armature.lifecycle.TransitionNotAllowedException;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;

/**
 * A pinned answer's lifecycle state: {@code FRESH}, {@code STALE}, {@code REFRESHING}, or {@code FAILED}
 * (SPEC-INC-05, 05b, decision 7).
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
 * The third lifecycle behind {@code LifecycleEngine}, after the board's and the composition's. It decides
 * whether a pinned answer may be refreshed (the {@code arm:refresh} link) and keeps two refreshes from
 * running at once.
 *
 * <h2>How to extend</h2>
 * Add a record to {@code permits} and to {@code PinnedAnswerLifecycle.STATES}, override the operations it
 * allows, and list them in {@link #allowedEvents()}. {@code PinnedAnswerLifecycleTest} checks that the two
 * agree and writes the diagram.
 *
 * <h2>See also</h2>
 * {@link PinnedAnswerLifecycle}, {@link PinnedAnswerEvent}, {@code docs/patterns/state.md}.
 */
@DesignPattern(pattern = Pattern.STATE, role = "State", doc = "docs/patterns/state.md")
@SolidPrinciple(value = Principle.OPEN_CLOSED, note = "A new pinned answer state is a new record.")
public sealed interface PinnedAnswerState permits PinnedAnswerState.Fresh, PinnedAnswerState.Stale,
        PinnedAnswerState.Refreshing, PinnedAnswerState.Failed {

    /** The state's name as it appears in resources, for example {@code FRESH}. */
    String name();

    /** The events this state accepts. Must match the operations the state overrides. */
    Set<PinnedAnswerEvent> allowedEvents();

    default PinnedAnswerState markStale() {
        throw refuse(PinnedAnswerEvent.MARK_STALE);
    }

    default PinnedAnswerState refresh() {
        throw refuse(PinnedAnswerEvent.REFRESH);
    }

    default PinnedAnswerState succeed() {
        throw refuse(PinnedAnswerEvent.SUCCEED);
    }

    default PinnedAnswerState fail() {
        throw refuse(PinnedAnswerEvent.FAIL);
    }

    private TransitionNotAllowedException refuse(PinnedAnswerEvent event) {
        return new TransitionNotAllowedException(name(), event.name());
    }

    /** The value is as current as the last refresh says: it may go stale, or be refreshed anyway. */
    record Fresh() implements PinnedAnswerState {
        @Override
        public String name() {
            return "FRESH";
        }

        @Override
        public Set<PinnedAnswerEvent> allowedEvents() {
            return Set.of(PinnedAnswerEvent.MARK_STALE, PinnedAnswerEvent.REFRESH);
        }

        @Override
        public PinnedAnswerState markStale() {
            return new Stale();
        }

        @Override
        public PinnedAnswerState refresh() {
            return new Refreshing();
        }
    }

    /** The data may have changed since the last refresh: its source said so, or the value is old. */
    record Stale() implements PinnedAnswerState {
        @Override
        public String name() {
            return "STALE";
        }

        @Override
        public Set<PinnedAnswerEvent> allowedEvents() {
            return Set.of(PinnedAnswerEvent.REFRESH);
        }

        @Override
        public PinnedAnswerState refresh() {
            return new Refreshing();
        }
    }

    /** A refresh is reading the data now; nothing else may start one until it ends. */
    record Refreshing() implements PinnedAnswerState {
        @Override
        public String name() {
            return "REFRESHING";
        }

        @Override
        public Set<PinnedAnswerEvent> allowedEvents() {
            return Set.of(PinnedAnswerEvent.SUCCEED, PinnedAnswerEvent.FAIL);
        }

        @Override
        public PinnedAnswerState succeed() {
            return new Fresh();
        }

        @Override
        public PinnedAnswerState fail() {
            return new Failed();
        }
    }

    /** The last refresh could not read the data; the value is the last one read, and it can be tried again. */
    record Failed() implements PinnedAnswerState {
        @Override
        public String name() {
            return "FAILED";
        }

        @Override
        public Set<PinnedAnswerEvent> allowedEvents() {
            return Set.of(PinnedAnswerEvent.REFRESH);
        }

        @Override
        public PinnedAnswerState refresh() {
            return new Refreshing();
        }
    }
}
