package com.addf.backend.armature.answer;

import java.util.Locale;
import java.util.function.UnaryOperator;

/**
 * The events a pinned answer's lifecycle understands. Each carries the {@link PinnedAnswerState}
 * operation it triggers, so firing one needs no {@code switch}: the current state decides. Only
 * {@link #REFRESH} is offered to clients, as {@code arm:refresh}; the server fires the others.
 */
public enum PinnedAnswerEvent {
    MARK_STALE(PinnedAnswerState::markStale),
    REFRESH(PinnedAnswerState::refresh),
    SUCCEED(PinnedAnswerState::succeed),
    FAIL(PinnedAnswerState::fail);

    private final UnaryOperator<PinnedAnswerState> operation;

    PinnedAnswerEvent(UnaryOperator<PinnedAnswerState> operation) {
        this.operation = operation;
    }

    /** The event's name in diagrams and addresses: {@code refresh}, {@code mark-stale}. */
    public String pathName() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    PinnedAnswerState applyTo(PinnedAnswerState state) {
        return operation.apply(state);
    }
}
