package com.addf.backend.armature.board.internal.jdbc;

import org.springframework.data.relational.core.mapping.Table;

/** One row of a board, in the {@code board_row} table, ordered by its {@code position}. */
@Table("board_row")
public record BoardRowRecord(String rowId, String layout, String contentWidth) {
}
