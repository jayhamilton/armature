package com.addf.backend.armature.answer;

import java.time.Instant;
import java.util.UUID;

/**
 * A fact about a pinned answer, published in the same transaction as the change (SPEC-INC-05, 05b),
 * shaped like the board's lifecycle events for Kafka and CloudEvents: a stable {@link #type()}, a
 * {@link #subject()} that is the pinned answer's id, and an {@link #id()} listeners dedupe on. Each
 * event's JSON Schema is in {@code contracts/events/}, its catalog page in {@code docs/api/events/}.
 * The first listeners arrive with channels (INC-09), which notify people when a pinned answer changes.
 */
public sealed interface PinnedAnswerFact permits AnswerPinned, PinnedAnswerRefreshed, PinnedAnswerRefreshFailed {

    /** The event's own id, unique per event. */
    UUID id();

    /** When the change was saved. */
    Instant time();

    /** The pinned answer's id. */
    String subject();

    /** The pinned answer's organization. */
    String organization();

    /** The stable type name, such as {@code dev.armature.answer.pinned}. */
    String type();

    /** The version of the event's schema; a breaking change is a new type, never a new version here. */
    default int schemaVersion() {
        return 1;
    }
}
