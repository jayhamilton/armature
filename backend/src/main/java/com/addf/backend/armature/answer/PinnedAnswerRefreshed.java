package com.addf.backend.armature.answer;

import java.time.Instant;
import java.util.UUID;

import org.jmolecules.event.annotation.DomainEvent;

/**
 * A pinned answer was refreshed: its data source answered, and the pinned answer is {@code FRESH}. Schema:
 * {@code contracts/events/dev.armature.answer.refreshed.v1.schema.json}.
 *
 * @param board the board the pinned gadget is on
 * @param gadgetInstance the pinned gadget's id
 * @param changed whether the value differs from the one read before
 * @param cause why it was refreshed: {@code pushed}, {@code due}, or {@code asked} (since INC-09c)
 */
@DomainEvent(namespace = "answer", name = "refreshed")
public record PinnedAnswerRefreshed(UUID id, Instant time, String subject, String organization, String board,
        String gadgetInstance, boolean changed, String cause) implements PinnedAnswerFact {

    public static final String TYPE = "dev.armature.answer.refreshed";

    @Override
    public String type() {
        return TYPE;
    }
}
