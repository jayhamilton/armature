package com.addf.backend.armature.board;

import java.time.Instant;
import java.util.UUID;

/**
 * A fact about a board's lifecycle: one is published for every transition that succeeds, in the same
 * transaction as the change (SPEC-INC-02, 02b). Each event is shaped for Kafka and CloudEvents: a stable
 * {@link #type()}, a {@link #subject()} that is the board's id (the future partition key), and an
 * {@link #id()} listeners dedupe on. It says who changed what, not the whole board (decision 7).
 *
 * <p>Each event's JSON Schema is in {@code contracts/events/}, and its catalog page in
 * {@code docs/api/events/}.
 */
public sealed interface BoardLifecycleEvent
        permits BoardPublished, BoardDiscarded, BoardLocked, BoardUnlocked, BoardArchived {

    /** The event's own id, unique per event; a listener that sees it twice has seen it before. */
    UUID id();

    /** When the transition was saved. */
    Instant time();

    /** The board's id. */
    String subject();

    /** The board's organization. */
    String organization();

    /** The user who fired the transition. */
    String actor();

    /** The state the board left, such as {@code PUBLISHED}. */
    String from();

    /** The state the board is in now, such as {@code LOCKED}. */
    String to();

    /** The board's version after the transition, the one its {@code ETag} carries. */
    long boardVersion();

    /** The stable type name, such as {@code dev.armature.board.locked}. */
    String type();

    /** The version of the event's schema; a breaking change is a new type, never a new version here. */
    default int schemaVersion() {
        return 1;
    }

    /** Makes the event a transition raises; each {@link BoardEvent} names its record's constructor. */
    @FunctionalInterface
    interface Factory {
        BoardLifecycleEvent create(UUID id, Instant time, String subject, String organization, String actor,
                String from, String to, long boardVersion);
    }
}
