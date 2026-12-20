package com.addf.backend.armature.board;

import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

import com.addf.backend.armature.identity.Permission;

/**
 * The events a board's lifecycle understands. Each event carries the {@link BoardState} operation
 * it triggers, so firing an event needs no {@code switch}: the event calls the operation, and the
 * current state decides whether to allow it.
 */
public enum BoardEvent {
    PUBLISH(BoardState::publish, Permission.BOARD_PUBLISH, BoardPublished::new),
    DISCARD(BoardState::discard, Permission.BOARD_ARCHIVE, BoardDiscarded::new),
    LOCK(BoardState::lock, Permission.BOARD_LOCK, BoardLocked::new),
    UNLOCK(BoardState::unlock, Permission.BOARD_LOCK, BoardUnlocked::new),
    ARCHIVE(BoardState::archive, Permission.BOARD_ARCHIVE, BoardArchived::new);

    private final UnaryOperator<BoardState> operation;
    private final Permission permission;
    private final BoardLifecycleEvent.Factory fact;

    BoardEvent(UnaryOperator<BoardState> operation, Permission permission, BoardLifecycleEvent.Factory fact) {
        this.operation = operation;
        this.permission = permission;
        this.fact = fact;
    }

    /**
     * The domain event this transition raises, from the board before and after it (SPEC-INC-02, 02b).
     * Naming the record here means a new transition cannot forget its event.
     */
    BoardLifecycleEvent fact(UUID id, Board before, Board after, String actor) {
        return fact.create(id, after.lastUpdate(), after.id(), after.ownership().organizationId(), actor,
                before.state().name(), after.state().name(), after.version());
    }

    /** What an actor needs to fire this event (SPEC-INC-02, scope 1). */
    public Permission permission() {
        return permission;
    }

    /** The event's place in a board's address and its link relation: {@code lock}, {@code arm:lock}. */
    public String pathName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public String relation() {
        return "arm:" + pathName();
    }

    /** The event a board address names, such as {@code lock}; empty for any other word. */
    public static Optional<BoardEvent> fromPath(String pathName) {
        return Arrays.stream(values()).filter(event -> event.pathName().equals(pathName)).findFirst();
    }

    /** Asks {@code state} to handle this event; the state throws if it refuses. */
    BoardState applyTo(BoardState state) {
        return operation.apply(state);
    }
}
