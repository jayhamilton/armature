package com.addf.backend.armature.board;

import java.time.Instant;
import java.util.UUID;

import org.jmolecules.event.annotation.DomainEvent;

/** A board was published: the {@link BoardEvent#PUBLISH} transition succeeded. Schema: {@code contracts/events/dev.armature.board.published.v1.schema.json}. */
@DomainEvent(namespace = "board", name = "published")
public record BoardPublished(UUID id, Instant time, String subject, String organization, String actor, String from,
        String to, long boardVersion) implements BoardLifecycleEvent {

    public static final String TYPE = "dev.armature.board.published";

    @Override
    public String type() {
        return TYPE;
    }
}
