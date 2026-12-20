package com.addf.backend.armature.board;

import java.time.Instant;
import java.util.UUID;

import org.jmolecules.event.annotation.DomainEvent;

/** A board was discarded: the {@link BoardEvent#DISCARD} transition succeeded. Schema: {@code contracts/events/dev.armature.board.discarded.v1.schema.json}. */
@DomainEvent(namespace = "board", name = "discarded")
public record BoardDiscarded(UUID id, Instant time, String subject, String organization, String actor, String from,
        String to, long boardVersion) implements BoardLifecycleEvent {

    public static final String TYPE = "dev.armature.board.discarded";

    @Override
    public String type() {
        return TYPE;
    }
}
