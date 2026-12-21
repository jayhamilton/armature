package com.addf.backend.armature.board.internal.jdbc;

import java.util.List;

import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

/** Spring Data JDBC's repository for {@link BoardCompositionRecord}; only the adapter uses it. */
interface BoardCompositionRecords extends ListCrudRepository<BoardCompositionRecord, String> {

    @Query("SELECT * FROM board_composition WHERE organization_id = :organizationId AND author_id = :authorId "
            + "ORDER BY creation_date DESC")
    List<BoardCompositionRecord> findByAuthorNewestFirst(String organizationId, String authorId);
}
