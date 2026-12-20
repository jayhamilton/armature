package com.addf.backend.armature.board.internal.jdbc;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

/** Spring Data JDBC's repository for {@link BoardRecord}; used only by {@link JdbcBoardRepository}. */
interface BoardRecords extends ListCrudRepository<BoardRecord, String> {

    /** Every board in the order it was inserted, which is oldest first. */
    @Query("SELECT * FROM board ORDER BY seq")
    List<BoardRecord> findAllOldestFirst();

    @Query("SELECT * FROM board WHERE organization_id = :organizationId ORDER BY seq")
    List<BoardRecord> findAllInOrganizationOldestFirst(String organizationId);

    @Query("SELECT board_id FROM gadget_instance WHERE gadget_id = :gadgetId")
    Optional<String> findBoardIdByGadgetId(String gadgetId);

    @Query("SELECT version FROM board WHERE id = :id")
    Optional<Long> findVersionById(String id);
}
