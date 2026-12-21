package com.addf.backend.armature.board;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.function.UnaryOperator;

/**
 * The events a board composition's lifecycle understands. Each carries the {@link CompositionState}
 * operation it triggers, so firing one needs no {@code switch}: the current state decides.
 */
public enum CompositionEvent {
    APPLY(CompositionState::apply, "Apply this composition to the board", "applied"),
    REJECT(CompositionState::reject, "Reject this composition", "rejected"),
    UNDO(CompositionState::undo, "Undo this composition", "undone");

    private final UnaryOperator<CompositionState> operation;
    private final String title;
    private final String pastParticiple;

    CompositionEvent(UnaryOperator<CompositionState> operation, String title, String pastParticiple) {
        this.operation = operation;
        this.title = title;
        this.pastParticiple = pastParticiple;
    }

    /** For messages: "cannot be applied". */
    public String pastParticiple() {
        return pastParticiple;
    }

    /** The event's place in a composition's address and its link relation: {@code apply}, {@code arm:apply}. */
    public String pathName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String relation() {
        return "arm:" + pathName();
    }

    /** The link's title. */
    public String title() {
        return title;
    }

    public static Optional<CompositionEvent> fromPath(String pathName) {
        return Arrays.stream(values()).filter(event -> event.pathName().equals(pathName)).findFirst();
    }

    CompositionState applyTo(CompositionState state) {
        return operation.apply(state);
    }
}
