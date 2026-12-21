package com.addf.backend.armature.board.internal.jdbc;

import java.util.List;
import java.util.Optional;

import com.addf.backend.armature.board.BoardChange;
import com.addf.backend.armature.board.BoardComposition;
import com.addf.backend.armature.board.BoardCompositionLifecycle;
import com.addf.backend.armature.board.BoardCompositionRepository;
import com.addf.backend.armature.board.BoardProposal;
import com.addf.backend.armature.board.CompositionChangedException;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Board compositions in PostgreSQL through Spring Data JDBC, on the {@code postgres} profile, mapped to
 * and from {@link BoardCompositionRecord} the way {@link JdbcBoardRepository} maps boards.
 */
@SecondaryAdapter
@Repository
@Profile("postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class JdbcBoardCompositionRepository implements BoardCompositionRepository {

    private static final TypeReference<List<BoardChange>> CHANGES = new TypeReference<>() {
    };

    private final BoardCompositionRecords records;
    private final BoardCompositionLifecycle lifecycle;
    private final JsonMapper mapper;

    JdbcBoardCompositionRepository(BoardCompositionRecords records, BoardCompositionLifecycle lifecycle,
            JsonMapper mapper) {
        this.records = records;
        this.lifecycle = lifecycle;
        this.mapper = mapper;
    }

    @Override
    public Optional<BoardComposition> findById(String id) {
        return records.findById(id).map(this::toComposition);
    }

    @Override
    public List<BoardComposition> findByAuthor(String organizationId, String authorId) {
        return records.findByAuthorNewestFirst(organizationId, authorId).stream().map(this::toComposition).toList();
    }

    /** Compare and set on {@code version}, as {@link JdbcBoardRepository#save} does for boards. */
    @Override
    public BoardComposition save(BoardComposition composition) {
        try {
            records.save(toRecord(composition));
            return composition;
        } catch (RuntimeException failure) {
            for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
                if (cause instanceof OptimisticLockingFailureException || cause instanceof DuplicateKeyException) {
                    throw new CompositionChangedException(composition.id());
                }
            }
            throw failure;
        }
    }

    private BoardCompositionRecord toRecord(BoardComposition composition) {
        return new BoardCompositionRecord(composition.id(), composition.organizationId(), composition.authorId(),
                composition.boardId(), composition.newBoard(), composition.baseVersion(), json(composition.proposal()),
                json(composition.changes()), composition.state().name(), composition.version() - 1,
                composition.creationDate(), composition.lastUpdate(),
                composition.previous() == null ? null : json(composition.previous()), composition.appliedVersion());
    }

    private BoardComposition toComposition(BoardCompositionRecord record) {
        return new BoardComposition(record.id(), record.organizationId(), record.authorId(), record.boardId(),
                record.newBoard(), record.baseVersion(), mapper.readValue(record.proposal().json(), BoardProposal.class),
                mapper.readValue(record.changes().json(), CHANGES), lifecycle.state(record.state()), record.version(),
                record.creationDate(), record.lastUpdate(),
                record.previous() == null ? null : mapper.readValue(record.previous().json(), BoardProposal.class),
                record.appliedVersion());
    }

    private JsonDocument json(Object value) {
        return new JsonDocument(mapper.writeValueAsString(value));
    }
}
