package com.addf.backend.armature.board;

import java.time.Instant;
import java.util.UUID;

import org.jmolecules.event.annotation.DomainEvent;

/** A board was locked: the {@link BoardEvent#LOCK} transition succeeded. Schema: {@code contracts/events/dev.armature.board.locked.v1.schema.json}. */
@DomainEvent(namespace = "board", name = "locked")
public record BoardLocked(UUID id, Instant time, String subject, String organization, String actor, String from,
        String to, long boardVersion) implements BoardLifecycleEvent {

    public static final String TYPE = "dev.armature.board.locked";

    @Override
    public String type() {
        return TYPE;
    }
}
