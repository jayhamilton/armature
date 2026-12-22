package com.addf.backend.armature.answer.internal;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.addf.backend.armature.answer.PinnedAnswer;
import com.addf.backend.armature.answer.PinnedAnswerChangedException;
import com.addf.backend.armature.answer.PinnedAnswerRepository;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

/** Pinned answers in memory, the zero setup default. */
@SecondaryAdapter
@Repository
@Profile("!postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class InMemoryPinnedAnswerRepository implements PinnedAnswerRepository {

    private final Map<String, PinnedAnswer> pinned = new LinkedHashMap<>();

    @Override
    public synchronized Optional<PinnedAnswer> findById(String id) {
        return Optional.ofNullable(pinned.get(id));
    }

    @Override
    public synchronized Optional<PinnedAnswer> findByAnswer(String answerId) {
        return pinned.values().stream().filter(found -> found.answerId().equals(answerId)).findFirst();
    }

    @Override
    public synchronized List<PinnedAnswer> findByOwner(String organizationId, String ownerId) {
        return pinned.values().stream()
                .filter(found -> found.organizationId().equals(organizationId) && found.ownerId().equals(ownerId))
                .sorted(Comparator.comparing(PinnedAnswer::creationDate).reversed())
                .toList();
    }

    @Override
    public synchronized List<PinnedAnswer> findAll() {
        return pinned.values().stream().sorted(Comparator.comparing(PinnedAnswer::refreshedAt)).toList();
    }

    @Override
    public synchronized PinnedAnswer save(PinnedAnswer answer) {
        PinnedAnswer stored = pinned.get(answer.id());
        boolean insert = answer.version() == 1 && stored == null && findByAnswer(answer.answerId()).isEmpty();
        boolean update = stored != null && stored.version() == answer.version() - 1;
        if (!insert && !update) {
            throw new PinnedAnswerChangedException(answer.id());
        }
        pinned.put(answer.id(), answer);
        return answer;
    }

    @Override
    public synchronized void delete(String id) {
        pinned.remove(id);
    }
}
