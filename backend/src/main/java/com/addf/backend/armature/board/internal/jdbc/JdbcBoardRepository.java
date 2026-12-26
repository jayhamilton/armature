package com.addf.backend.armature.board.internal.jdbc;

import java.util.List;
import java.util.Optional;

import com.addf.backend.armature.board.Board;
import com.addf.backend.armature.board.BoardDetails;
import com.addf.backend.armature.board.BoardLifecycle;
import com.addf.backend.armature.board.BoardRepository;
import com.addf.backend.armature.board.BoardRow;
import com.addf.backend.armature.board.BoardVersionConflictException;
import com.addf.backend.armature.board.GadgetInstance;
import com.addf.backend.armature.board.Ownership;
import com.addf.backend.armature.board.RowLayout;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;

/**
 * Boards in PostgreSQL through Spring Data JDBC (ADR-0003), on the {@code postgres} profile.
 *
 * <h2>Pattern</h2>
 * Adapter: implements the domain's {@link BoardRepository} port with Spring Data JDBC, mapping
 * each {@code Board} to a {@link BoardRecord} and back. Neither side knows the other's shape.
 *
 * <h2>Principle</h2>
 * Liskov substitution: it passes the same {@code BoardRepositoryContract} as the in memory adapter,
 * so {@code BoardService} works the same with either.
 *
 * <h2>Why here</h2>
 * Boards have to outlive the process and be shared by every client. Spring Data JDBC loads and
 * saves a whole aggregate with no lazy loading or session state, which keeps the SQL visible.
 *
 * <h2>How to extend</h2>
 * A new column is a Flyway migration, a component on the record, and a line in each mapping
 * method here. Run {@code JdbcBoardRepositoryTest} afterwards.
 *
 * <h2>See also</h2>
 * {@code docs/patterns/adapter.md}, {@code src/main/resources/db/migration}.
 */
@SecondaryAdapter
@Repository
@Profile("postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class JdbcBoardRepository implements BoardRepository {

    private final BoardRecords records;
    private final BoardLifecycle lifecycle;

    JdbcBoardRepository(BoardRecords records, BoardLifecycle lifecycle) {
        this.records = records;
        this.lifecycle = lifecycle;
    }

    @Override
    public List<Board> findAll() {
        return records.findAllOldestFirst().stream().map(this::toBoard).toList();
    }

    @Override
    public List<Board> findAllInOrganization(String organizationId) {
        return records.findAllInOrganizationOldestFirst(organizationId).stream().map(this::toBoard).toList();
    }

    @Override
    public Optional<Board> findById(String id) {
        return records.findById(id).map(this::toBoard);
    }

    @Override
    public Optional<Board> findByGadgetInstanceId(String gadgetInstanceId) {
        return records.findBoardIdByGadgetId(gadgetInstanceId).flatMap(this::findById);
    }

    /**
     * Inserts a board at version 1; otherwise updates with Spring Data JDBC's optimistic locking,
     * which runs {@code UPDATE board SET ..., version = ? WHERE id = ? AND version = ?} with the
     * version this change was made from. No row updated means someone saved first; an insert that
     * finds the id taken means the same.
     */
    @Override
    public Board save(Board board) {
        try {
            records.save(toRecord(board));
            return board;
        } catch (RuntimeException failure) {
            // Spring Data JDBC may wrap the refusal (in DbActionExecutionException), so look at the causes.
            if (causedBy(failure, OptimisticLockingFailureException.class)
                    || causedBy(failure, DuplicateKeyException.class)) {
                throw new BoardVersionConflictException(board.id(), records.findVersionById(board.id()).orElse(0L));
            }
            throw failure;
        }
    }

    @Override
    public boolean deleteById(String id) {
        if (!records.existsById(id)) {
            return false;
        }
        records.deleteById(id);
        return true;
    }

    /**
     * The record for a board. It carries the version this change was made from, one below the
     * board's: Spring Data JDBC treats a record at version 0 as new and inserts it at version 1, and
     * updates any other record only where the stored version equals the record's, adding one. Both
     * paths therefore store exactly the board's own version.
     */
    private static BoardRecord toRecord(Board board) {
        BoardDetails details = board.details();
        long madeFrom = board.version() - 1;
        return new BoardRecord(board.id(), board.ownership().organizationId(), board.ownership().ownerId(),
                details.title(), details.description(), details.icon(),
                details.contentWidth(), board.state().name(), madeFrom, board.creationDate(), board.lastUpdate(),
                board.rows().stream().map(row -> new BoardRowRecord(row.id(), row.layout().value(), row.contentWidth())).toList(),
                board.gadgets().stream()
                        .map(gadget -> new GadgetInstanceRecord(gadget.id(), gadget.type(), gadget.title(),
                                gadget.rowId(), gadget.column(), gadget.order(),
                                new GadgetProperties(gadget.properties())))
                        .toList());
    }

    private Board toBoard(BoardRecord record) {
        return new Board(record.id(), new Ownership(record.organizationId(), record.ownerId()),
                new BoardDetails(record.title(), record.description(), record.icon(), record.contentWidth()),
                lifecycle.state(record.state()), record.version(), record.creationDate(), record.lastUpdate(),
                record.rows().stream()
                        .map(row -> new BoardRow(row.rowId(), RowLayout.fromValue(row.layout()).orElseThrow(),
                                row.contentWidth()))
                        .toList(),
                record.gadgets().stream()
                        .map(gadget -> new GadgetInstance(gadget.gadgetId(), gadget.type(), gadget.title(),
                                gadget.rowId(), gadget.columnIndex(), gadget.orderIndex(),
                                gadget.properties() == null ? null : gadget.properties().values()))
                        .toList());
    }

    private static boolean causedBy(Throwable failure, Class<? extends Throwable> type) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (type.isInstance(cause)) {
                return true;
            }
        }
        return false;
    }
}
