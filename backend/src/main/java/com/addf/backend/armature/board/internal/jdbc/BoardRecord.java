package com.addf.backend.armature.board.internal.jdbc;

import java.time.Instant;
import java.util.List;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.MappedCollection;
import org.springframework.data.relational.core.mapping.Table;

/**
 * A board as PostgreSQL keeps it: one {@code board} row, with its rows and gadget instances as
 * child tables, loaded and saved by Spring Data JDBC as one aggregate.
 *
 * <p>This record is the storage shape only; {@link JdbcBoardRepository} maps it to and from the
 * domain's {@code Board}, so nothing in the domain carries a persistence annotation.
 *
 * @param version the board's version. Spring Data JDBC's {@code @Version} inserts a record at 0 as
 *        version 1 and turns every update into a compare and set on it ({@code ... WHERE version = ?});
 *        see {@link JdbcBoardRepository#save}
 */
@Table("board")
public record BoardRecord(@Id String id, String organizationId, String ownerId, String title, String description, String icon, String contentWidth,
        String illustration, String state, @Version long version, Instant creationDate, Instant lastUpdate,
        @MappedCollection(idColumn = "board_id", keyColumn = "position") List<BoardRowRecord> rows,
        @MappedCollection(idColumn = "board_id", keyColumn = "position") List<GadgetInstanceRecord> gadgets) {
}
