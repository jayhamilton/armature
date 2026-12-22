package com.addf.backend.armature.answer;

import java.util.List;
import java.util.Optional;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/**
 * Where answers are kept: in memory by default, PostgreSQL on the {@code postgres} profile.
 *
 * <h2>Pattern</h2>
 * Adapter, from the domain's side: this is the port.
 *
 * <h2>Principle</h2>
 * Liskov substitution: both adapters pass {@code AnswerRepositoryContract}.
 *
 * <h2>Why here</h2>
 * Two adapters, as for boards (ADR-0003): an answer must still be there to pin after a restart.
 *
 * <h2>How to extend</h2>
 * Implement this interface as a {@code @SecondaryAdapter} and extend the contract test.
 *
 * <h2>See also</h2>
 * {@code BoardCompositionRepository}, {@code docs/patterns/adapter.md}.
 */
@SecondaryPort
@DesignPattern(pattern = Pattern.ADAPTER, role = "Target", doc = "docs/patterns/adapter.md")
@SolidPrinciple(value = Principle.LISKOV_SUBSTITUTION, note = "Every adapter passes AnswerRepositoryContract.")
public interface AnswerRepository {

    Optional<Answer> findById(String id);

    /** One person's answers in one organization, newest first. */
    List<Answer> findByAuthor(String organizationId, String authorId);

    /**
     * Keeps a new answer. Answers never change, so this only inserts.
     *
     * @throws IllegalStateException when an answer with this id is already kept
     */
    Answer save(Answer answer);
}
