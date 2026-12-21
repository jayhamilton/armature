package com.addf.backend.armature.board.internal;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.addf.backend.armature.board.BoardComposition;
import com.addf.backend.armature.board.BoardCompositionRepository;
import com.addf.backend.armature.board.CompositionChangedException;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

/** Board compositions in memory, the zero setup default, like {@link InMemoryBoardRepository}. */
@SecondaryAdapter
@Repository
@Profile("!postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class InMemoryBoardCompositionRepository implements BoardCompositionRepository {

    private final Map<String, BoardComposition> compositions = new LinkedHashMap<>();

    @Override
    public synchronized Optional<BoardComposition> findById(String id) {
        return Optional.ofNullable(compositions.get(id));
    }

    @Override
    public synchronized List<BoardComposition> findByAuthor(String organizationId, String authorId) {
        return compositions.values().stream()
                .filter(composition -> composition.organizationId().equals(organizationId)
                        && composition.authorId().equals(authorId))
                .sorted(Comparator.comparing(BoardComposition::creationDate).reversed())
                .toList();
    }

    @Override
    public synchronized BoardComposition save(BoardComposition composition) {
        BoardComposition stored = compositions.get(composition.id());
        boolean insert = composition.version() == 1 && stored == null;
        boolean update = stored != null && stored.version() == composition.version() - 1;
        if (!insert && !update) {
            throw new CompositionChangedException(composition.id());
        }
        compositions.put(composition.id(), composition);
        return composition;
    }
}
