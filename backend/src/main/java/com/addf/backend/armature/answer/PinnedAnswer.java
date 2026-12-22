package com.addf.backend.armature.answer;

import java.time.Instant;

import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;
import tools.jackson.databind.JsonNode;

/**
 * An answer pinned to a board (SPEC-INC-05, 05b): the gadget it became, where it stands in its
 * lifecycle, and the value of its last refresh. The gadget reads its own data as every gadget does; this
 * keeps the answer current on the server, for whatever reads answers without a browser (decision 9).
 * Immutable; every change returns a pinned answer with {@code version} one higher.
 *
 * @param ownerId the person who pinned it; refreshes run as them, and nobody else can read it
 * @param answerId the answer it was pinned from
 * @param boardId the board the gadget was put on
 * @param gadgetId the gadget the answer became
 * @param value the data as last refreshed
 * @param refreshedAt when the value was read
 * @param failure why the last refresh failed, while {@code FAILED}; {@code null} otherwise
 */
@AggregateRoot
public record PinnedAnswer(@Identity String id, String organizationId, String ownerId, String answerId,
        String question, String boardId, String gadgetId, PinnedAnswerState state, JsonNode value,
        Instant refreshedAt, RefreshFailure failure, long version, Instant creationDate, Instant lastUpdate) {

    /** A new pinned answer, {@code FRESH} with the answer's own data. */
    public static PinnedAnswer pin(String id, Answer answer, String boardId, String gadgetId, PinnedAnswerState initial,
            Instant now) {
        return new PinnedAnswer(id, answer.organizationId(), answer.authorId(), answer.id(), answer.question(), boardId,
                gadgetId, initial, answer.value(), answer.answeredAt(), null, 1, now, now);
    }

    /** The same pinned answer in another state. */
    public PinnedAnswer transitioned(PinnedAnswerState next, Instant now) {
        return new PinnedAnswer(id, organizationId, ownerId, answerId, question, boardId, gadgetId, next, value,
                refreshedAt, failure, version + 1, creationDate, now);
    }

    /** A refresh read {@code read}: the new value, and no failure. */
    public PinnedAnswer refreshed(PinnedAnswerState next, JsonNode read, Instant now) {
        return new PinnedAnswer(id, organizationId, ownerId, answerId, question, boardId, gadgetId, next, read, now,
                null, version + 1, creationDate, now);
    }

    /** A refresh failed: the value stays as last read. */
    public PinnedAnswer failed(PinnedAnswerState next, RefreshFailure why, Instant now) {
        return new PinnedAnswer(id, organizationId, ownerId, answerId, question, boardId, gadgetId, next, value,
                refreshedAt, why, version + 1, creationDate, now);
    }
}
