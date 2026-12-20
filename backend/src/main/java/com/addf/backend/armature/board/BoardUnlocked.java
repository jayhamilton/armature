package com.addf.backend.armature.board;

import java.time.Instant;
import java.util.UUID;

import org.jmolecules.event.annotation.DomainEvent;

/** A board was unlocked: the {@link BoardEvent#UNLOCK} transition succeeded. Schema: {@code contracts/events/dev.armature.board.unlocked.v1.schema.json}. */
@DomainEvent(namespace = "board", name = "unlocked")
public record BoardUnlocked(UUID id, Instant time, String subject, String organization, String actor, String from,
        String to, long boardVersion) implements BoardLifecycleEvent {

    public static final String TYPE = "dev.armature.board.unlocked";

    @Override
    public String type() {
        return TYPE;
    }
}
