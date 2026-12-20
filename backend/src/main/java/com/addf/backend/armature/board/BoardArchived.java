package com.addf.backend.armature.board;

import java.time.Instant;
import java.util.UUID;

import org.jmolecules.event.annotation.DomainEvent;

/** A board was archived: the {@link BoardEvent#ARCHIVE} transition succeeded. Schema: {@code contracts/events/dev.armature.board.archived.v1.schema.json}. */
@DomainEvent(namespace = "board", name = "archived")
public record BoardArchived(UUID id, Instant time, String subject, String organization, String actor, String from,
        String to, long boardVersion) implements BoardLifecycleEvent {

    public static final String TYPE = "dev.armature.board.archived";

    @Override
    public String type() {
        return TYPE;
    }
}
