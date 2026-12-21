package com.addf.backend.armature.datasource;

/**
 * A watched gadget's data may be different now (ADR-0009): its source pushed a change, or a poll found
 * a different value. The event stream turns it into {@code gadget.data.changed} for the board's clients.
 */
public record GadgetDataChanged(String boardId, String gadgetId) {
}
