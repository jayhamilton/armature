package com.addf.backend.armature.board.internal.jdbc;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Table;

/**
 * A board composition as PostgreSQL keeps it: one {@code board_composition} row, its proposal, diff, and
 * previous board as JSONB. {@code version} works as on {@link BoardRecord}.
 */
@Table("board_composition")
public record BoardCompositionRecord(@Id String id, String organizationId, String authorId, String boardId,
        boolean newBoard, long baseVersion, JsonDocument proposal, JsonDocument changes, String state,
        @Version long version, Instant creationDate, Instant lastUpdate, JsonDocument previous, long appliedVersion) {
}
