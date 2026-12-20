package com.addf.backend.armature.board.internal;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.addf.backend.armature.board.Board;
import com.addf.backend.armature.board.BoardRepository;
import com.addf.backend.armature.board.BoardVersionConflictException;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

/**
 * Boards in memory: the zero setup default (any profile but {@code postgres}), gone when the process
 * stops. Boards are immutable, so
 * keeping the instances themselves is safe; nobody can change a stored board without saving.
 */
@SecondaryAdapter
@Repository
@Profile("!postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class InMemoryBoardRepository implements BoardRepository {

    private final Map<String, Board> boards = new LinkedHashMap<>();

    @Override
    public synchronized List<Board> findAll() {
        return List.copyOf(boards.values());
    }

    @Override
    public synchronized List<Board> findAllInOrganization(String organizationId) {
        return boards.values().stream().filter(board -> board.ownership().belongsTo(organizationId)).toList();
    }

    @Override
    public synchronized Optional<Board> findById(String id) {
        return Optional.ofNullable(boards.get(id));
    }

    @Override
    public synchronized Optional<Board> findByGadgetInstanceId(String gadgetInstanceId) {
        return boards.values().stream()
                .filter(board -> board.gadget(gadgetInstanceId).isPresent())
                .findFirst();
    }

    /** Compare and set, under this object's lock: see {@link BoardRepository#save(Board)}. */
    @Override
    public synchronized Board save(Board board) {
        Board stored = boards.get(board.id());
        boolean insert = board.version() == 1 && stored == null;
        boolean update = stored != null && stored.version() == board.version() - 1;
        if (!insert && !update) {
            throw new BoardVersionConflictException(board.id(), stored == null ? 0 : stored.version());
        }
        boards.put(board.id(), board);
        return board;
    }

    @Override
    public synchronized boolean deleteById(String id) {
        return boards.remove(id) != null;
    }
}
