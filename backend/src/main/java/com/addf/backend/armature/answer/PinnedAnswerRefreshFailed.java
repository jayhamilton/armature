package com.addf.backend.armature.answer;

import java.time.Instant;
import java.util.UUID;

import org.jmolecules.event.annotation.DomainEvent;

/**
 * A pinned answer's refresh failed, and the pinned answer is {@code FAILED} with the value it had. Schema:
 * {@code contracts/events/dev.armature.answer.refresh-failed.v1.schema.json}.
 *
 * @param board the board the pinned gadget is on
 * @param gadgetInstance the pinned gadget's id
 * @param problem the slug of the problem the refresh ran into, such as {@code data-source-unavailable}
 */
@DomainEvent(namespace = "answer", name = "refresh-failed")
public record PinnedAnswerRefreshFailed(UUID id, Instant time, String subject, String organization, String board,
        String gadgetInstance, String problem) implements PinnedAnswerFact {

    public static final String TYPE = "dev.armature.answer.refresh-failed";

    @Override
    public String type() {
        return TYPE;
    }
}
