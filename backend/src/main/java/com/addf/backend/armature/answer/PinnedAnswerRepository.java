package com.addf.backend.armature.answer;

import java.util.List;
import java.util.Optional;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/**
 * Where pinned answers are kept: in memory by default, PostgreSQL on the {@code postgres} profile.
 *
 * <h2>Pattern</h2>
 * Adapter, from the domain's side: this is the port.
 *
 * <h2>Principle</h2>
 * Liskov substitution: both adapters pass {@code PinnedAnswerRepositoryContract}.
 *
 * <h2>Why here</h2>
 * Two adapters, as for answers: a pinned answer is kept current for weeks, across restarts.
 *
 * <h2>How to extend</h2>
 * Implement this interface as a {@code @SecondaryAdapter} and extend the contract test.
 *
 * <h2>See also</h2>
 * {@link AnswerRepository}, {@code docs/patterns/adapter.md}.
 */
@SecondaryPort
@DesignPattern(pattern = Pattern.ADAPTER, role = "Target", doc = "docs/patterns/adapter.md")
@SolidPrinciple(value = Principle.LISKOV_SUBSTITUTION, note = "Every adapter passes PinnedAnswerRepositoryContract.")
public interface PinnedAnswerRepository {

    Optional<PinnedAnswer> findById(String id);

    /** The pinned answer made from this answer, if it is pinned. */
    Optional<PinnedAnswer> findByAnswer(String answerId);

    /** One person's pinned answers in one organization, newest first. */
    List<PinnedAnswer> findByOwner(String organizationId, String ownerId);

    /** Every pinned answer, for the refresher, oldest refresh first. */
    List<PinnedAnswer> findAll();

    /**
     * Saves as a compare and set on {@code version}: version 1 is inserted when the id is free and the
     * answer is not pinned yet; any other version replaces the stored one only when it is one lower.
     *
     * @throws PinnedAnswerChangedException when the stored pinned answer is not the one this was made from
     */
    PinnedAnswer save(PinnedAnswer pinned);

    /** Forgets a pinned answer, when its gadget is gone. */
    void delete(String id);
}
