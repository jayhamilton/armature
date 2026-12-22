package com.addf.backend.armature.answer.internal;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.addf.backend.armature.answer.Answer;
import com.addf.backend.armature.answer.AnswerRepository;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

/** Answers in memory, the zero setup default, like the in memory board repository. */
@SecondaryAdapter
@Repository
@Profile("!postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class InMemoryAnswerRepository implements AnswerRepository {

    private final Map<String, Answer> answers = new LinkedHashMap<>();

    @Override
    public synchronized Optional<Answer> findById(String id) {
        return Optional.ofNullable(answers.get(id));
    }

    @Override
    public synchronized List<Answer> findByAuthor(String organizationId, String authorId) {
        return answers.values().stream()
                .filter(answer -> answer.organizationId().equals(organizationId) && answer.authorId().equals(authorId))
                .sorted(Comparator.comparing(Answer::answeredAt).reversed())
                .toList();
    }

    @Override
    public synchronized Answer save(Answer answer) {
        if (answers.putIfAbsent(answer.id(), answer) != null) {
            throw new IllegalStateException("Answer " + answer.id() + " is already kept.");
        }
        return answer;
    }
}
