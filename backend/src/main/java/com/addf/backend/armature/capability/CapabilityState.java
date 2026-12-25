package com.addf.backend.armature.capability;

import java.util.Set;

import com.addf.backend.armature.lifecycle.TransitionNotAllowedException;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;

/**
 * A capability's lifecycle state (plan, "Capability lifecycle"; SPEC-INC-06, decision 5): {@code DISCOVERED},
 * {@code VALIDATED}, {@code INACTIVE}, {@code ACTIVATING}, {@code ACTIVE}, {@code FAILED}, {@code DISABLED}.
 *
 * <h2>Pattern</h2>
 * State. This interface is the State role and each nested record a ConcreteState. Every operation is refused
 * by default; a state overrides only the transitions it allows.
 *
 * <h2>Principle</h2>
 * Open/Closed: a new state is a new record; the others do not change. The hierarchy is sealed, so the
 * compiler knows every state.
 *
 * <h2>Why here</h2>
 * The fourth of the plan's lifecycles behind {@code LifecycleEngine}. It decides which administrator links a
 * capability offers ({@code activate}, {@code retry}, {@code disable}, {@code enable}) and whether its
 * contributions are live ({@link #contributes()}).
 *
 * <h2>How to extend</h2>
 * Add a record to {@code permits} and to {@code CapabilityLifecycle.STATES}, override the operations it
 * allows, and list them in {@link #allowedEvents()}. {@code CapabilityLifecycleTest} checks that the two agree
 * and writes the diagram.
 *
 * <h2>See also</h2>
 * {@link CapabilityLifecycle}, {@link CapabilityEvent}, {@code docs/patterns/state.md}.
 */
@DesignPattern(pattern = Pattern.STATE, role = "State", doc = "docs/patterns/state.md")
@SolidPrinciple(value = Principle.OPEN_CLOSED, note = "A new capability state is a new record.")
public sealed interface CapabilityState permits CapabilityState.Discovered, CapabilityState.Validated, CapabilityState.Inactive, CapabilityState.Activating, CapabilityState.Active, CapabilityState.Failed, CapabilityState.Disabled {

    /** The state's name as it appears in resources, for example {@code ACTIVE}. */
    String name();

    /** The events this state accepts. Must match the operations the state overrides. */
    Set<CapabilityEvent> allowedEvents();

    /**
     * Whether a capability in this state offers its contributions (decision 7): before activation, as VS Code
     * does, and while active; never when failed or disabled.
     */
    default boolean contributes() {
        return false;
    }

    default CapabilityState validate() {
        throw refuse(CapabilityEvent.VALIDATE);
    }

    default CapabilityState install() {
        throw refuse(CapabilityEvent.INSTALL);
    }

    default CapabilityState activate() {
        throw refuse(CapabilityEvent.ACTIVATE);
    }

    default CapabilityState succeed() {
        throw refuse(CapabilityEvent.SUCCEED);
    }

    default CapabilityState fail() {
        throw refuse(CapabilityEvent.FAIL);
    }

    default CapabilityState retry() {
        throw refuse(CapabilityEvent.RETRY);
    }

    default CapabilityState disable() {
        throw refuse(CapabilityEvent.DISABLE);
    }

    default CapabilityState enable() {
        throw refuse(CapabilityEvent.ENABLE);
    }

    private TransitionNotAllowedException refuse(CapabilityEvent event) {
        return new TransitionNotAllowedException(name(), event.name());
    }

    /** Read from somewhere, not yet checked. */
    record Discovered() implements CapabilityState {
        @Override
        public String name() {
            return "DISCOVERED";
        }

        @Override
        public Set<CapabilityEvent> allowedEvents() {
            return Set.of(CapabilityEvent.VALIDATE);
        }

        @Override
        public CapabilityState validate() {
            return new Validated();
        }
    }

    /** The manifest passed every check and fits this platform's contract version. */
    record Validated() implements CapabilityState {
        @Override
        public String name() {
            return "VALIDATED";
        }

        @Override
        public Set<CapabilityEvent> allowedEvents() {
            return Set.of(CapabilityEvent.INSTALL);
        }

        @Override
        public CapabilityState install() {
            return new Inactive();
        }
    }

    /** Registered and offering its contributions; it activates on its first activation event or use. */
    record Inactive() implements CapabilityState {
        @Override
        public String name() {
            return "INACTIVE";
        }

        @Override
        public Set<CapabilityEvent> allowedEvents() {
            return Set.of(CapabilityEvent.ACTIVATE, CapabilityEvent.DISABLE);
        }

        @Override
        public boolean contributes() {
            return true;
        }

        @Override
        public CapabilityState activate() {
            return new Activating();
        }

        @Override
        public CapabilityState disable() {
            return new Disabled();
        }
    }

    /** Checking its dependencies and endpoints; nothing else may start an activation. */
    record Activating() implements CapabilityState {
        @Override
        public String name() {
            return "ACTIVATING";
        }

        @Override
        public Set<CapabilityEvent> allowedEvents() {
            return Set.of(CapabilityEvent.SUCCEED, CapabilityEvent.FAIL);
        }

        @Override
        public boolean contributes() {
            return true;
        }

        @Override
        public CapabilityState succeed() {
            return new Active();
        }

        @Override
        public CapabilityState fail() {
            return new Failed();
        }
    }

    /** Working: its dependencies are active and its endpoints answered. */
    record Active() implements CapabilityState {
        @Override
        public String name() {
            return "ACTIVE";
        }

        @Override
        public Set<CapabilityEvent> allowedEvents() {
            return Set.of(CapabilityEvent.DISABLE);
        }

        @Override
        public boolean contributes() {
            return true;
        }

        @Override
        public CapabilityState disable() {
            return new Disabled();
        }
    }

    /** Activation failed; it contributes nothing until an administrator retries it. */
    record Failed() implements CapabilityState {
        @Override
        public String name() {
            return "FAILED";
        }

        @Override
        public Set<CapabilityEvent> allowedEvents() {
            return Set.of(CapabilityEvent.RETRY, CapabilityEvent.DISABLE);
        }

        @Override
        public CapabilityState retry() {
            return new Activating();
        }

        @Override
        public CapabilityState disable() {
            return new Disabled();
        }
    }

    /** Switched off by an administrator; it contributes nothing until enabled. */
    record Disabled() implements CapabilityState {
        @Override
        public String name() {
            return "DISABLED";
        }

        @Override
        public Set<CapabilityEvent> allowedEvents() {
            return Set.of(CapabilityEvent.ENABLE);
        }

        @Override
        public CapabilityState enable() {
            return new Inactive();
        }
    }
}
