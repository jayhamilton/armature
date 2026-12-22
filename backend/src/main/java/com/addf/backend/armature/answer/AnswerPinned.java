package com.addf.backend.armature.answer;

import java.time.Instant;
import java.util.UUID;

import org.jmolecules.event.annotation.DomainEvent;

/**
 * An answer was pinned to a board as a gadget. Schema:
 * {@code contracts/events/dev.armature.answer.pinned.v1.schema.json}.
 *
 * @param actor the person who pinned it, who owns the pinned answer
 * @param answer the answer's id
 * @param board the board's id
 * @param gadgetInstance the new gadget's id
 */
@DomainEvent(namespace = "answer", name = "pinned")
public record AnswerPinned(UUID id, Instant time, String subject, String organization, String actor, String answer,
        String board, String gadgetInstance) implements PinnedAnswerFact {

    public static final String TYPE = "dev.armature.answer.pinned";

    @Override
    public String type() {
        return TYPE;
    }
}
